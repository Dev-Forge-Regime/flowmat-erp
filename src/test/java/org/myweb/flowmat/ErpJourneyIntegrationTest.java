package org.myweb.flowmat;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.myweb.flowmat.global.security.JwtProvider;
import org.myweb.flowmat.standin.MadeUpFlowMat;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** What is bought is sold and collected, with the service and a made-up FlowMat each answering over HTTP, and FlowMat stopping. */
@ActiveProfiles({"test", "over-http"})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "flowmat.api.read-timeout=1s")
class ErpJourneyIntegrationTest extends IntegrationTestSupport {
    private static final HttpServer FLOWMAT = flowMat();
    private static final Set<String> ASKED = ConcurrentHashMap.newKeySet();
    private static volatile MadeUpFlowMat answers;
    private static volatile boolean hanging;

    private final HttpClient http = HttpClient.newHttpClient();
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MadeUpFlowMat madeUp;
    @LocalServerPort private int port;
    private String project;

    @DynamicPropertySource
    static void whereFlowMatIs(DynamicPropertyRegistry registry) {
        registry.add("flowmat.api.base-url", () -> "http://127.0.0.1:" + FLOWMAT.getAddress().getPort() + "/api");
    }

    @BeforeEach
    void openProject() {
        answers = madeUp;
        hanging = false;
        ASKED.clear();
        project = UUID.randomUUID().toString();
        jdbc.update("insert into flowmat.project(project_id,project_name,owner_id) values (?,'Journey',?)", project, DEMO_OWNER);
    }

    @AfterAll
    static void stop() {
        FLOWMAT.stop(0);
    }

    @Test
    void whatIsBoughtIsSoldAndCollected() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        send("PUT", "/billing-profiles/" + project, Map.of("companyName", "Journey", "businessNumber", "123-45-67891"));
        String mill = send("POST", "/partners", Map.of("projectId", project, "partnerName", "Mill", "customer", false, "supplier", true))
            .path("partnerId").asText();
        String bakery = send("POST", "/partners", Map.of("projectId", project, "partnerName", "Bakery", "customer", true))
            .path("partnerId").asText();
        String flour = send("POST", "/items", Map.of("projectId", project, "itemCode", "FLOUR", "itemName", "flour", "itemType",
            "raw_material", "unitId", "unit_kg")).path("itemId").asText();

        // Bought: 10 kg at 800, received, invoiced with tax and paid.
        JsonNode draft = send("POST", "/purchase-orders", Map.of("projectId", project, "supplierName", "Mill",
            "lines", List.of(Map.of("itemId", flour, "quantity", 10, "unitPrice", 800))));
        String purchase = "/purchase-orders/" + draft.path("purchaseOrderId").asText();
        send("POST", purchase + "/order", null);
        JsonNode received = send("POST", purchase + "/receipts", Map.of("requestId", UUID.randomUUID().toString(), "lines",
            List.of(Map.of("lineId", draft.path("lines").get(0).path("lineId").asText(), "quantity", 10, "location", "RM"))));
        assertThat(received.path("status").asText()).isEqualTo("received");
        String stock = received.path("receipts").get(0).path("inventoryId").asText();
        JsonNode bill = send("POST", "/purchase-invoices", Map.of("projectId", project, "partnerId", mill, "receiptIds",
            List.of(received.path("receipts").get(0).path("receiptId").asText()), "issueDate", today.toString(), "taxType", "taxable",
            "requestId", UUID.randomUUID().toString()));
        same("8800", bill.path("totalAmount"));
        send("POST", "/supplier-payments", paid(mill, "paidOn", today, "8800"));
        same("0", send("GET", "/purchase-invoices/" + bill.path("invoiceId").asText(), null).path("balance"));

        // Sold: 4 kg at 1,500, shipped from what was received, invoiced and collected.
        JsonNode order = send("POST", "/sales-orders", Map.of("projectId", project, "partnerId", bakery, "orderDate", today.toString(),
            "lines", List.of(Map.of("itemId", flour, "quantity", 4, "unitPrice", 1500))));
        String orderId = order.path("salesOrderId").asText();
        JsonNode confirmed = send("POST", "/sales-orders/" + orderId + "/confirm", Map.of("expectedVersion", 0));
        assertThat(confirmed.path("lines").get(0).path("workOrders")).isEmpty();
        JsonNode shipment = send("POST", "/sales-shipments", Map.of("salesOrderId", orderId, "shippedOn", today.toString(),
            "requestId", UUID.randomUUID().toString(), "lines", List.of(Map.of("orderLineId",
                order.path("lines").get(0).path("lineId").asText(), "inventoryId", stock, "quantity", 4))));
        JsonNode invoice = send("POST", "/sales-invoices", Map.of("projectId", project, "partnerId", bakery, "shipmentIds",
            List.of(shipment.path("shipmentId").asText()), "issueDate", today.toString(), "taxType", "taxable",
            "requestId", UUID.randomUUID().toString()));
        same("6600", invoice.path("totalAmount"));
        send("POST", "/customer-payments", paid(bakery, "receivedOn", today, "6600"));
        same("0", send("GET", "/sales-invoices/" + invoice.path("invoiceId").asText(), null).path("balance"));

        // The stock left is what the ledger adds up to.
        same("6", send("GET", "/inventories/" + stock, null).path("quantity"));
        assertThat(jdbc.queryForObject("select sum(quantity_delta) from inventory_transaction where inventory_id = ?", BigDecimal.class, stock))
            .isEqualByComparingTo("6");
        assertThat(ASKED).containsExactlyInAnyOrder("/api/users/me", "/api/projects/" + project, "/api/project-members",
            "/api/projects/" + project + "/edition");
    }

    /** No answer is a refusal, nothing is written, and the next request after FlowMat is back is answered. */
    @Test
    void whileFlowMatHangsNothingIsReadOrWritten() throws Exception {
        Map<String, Object> partner = Map.of("projectId", project, "partnerName", "Later", "customer", true);
        hanging = true;
        assertThat(call("POST", "/partners", partner, DEMO_OWNER).statusCode()).isEqualTo(502);
        assertThat(call("GET", "/partners?projectId=" + project, null, DEMO_OWNER).statusCode()).isEqualTo(502);
        hanging = false;
        assertThat(send("GET", "/partners?projectId=" + project, null)).isEmpty();
        send("POST", "/partners", partner);
        assertThat(send("GET", "/partners?projectId=" + project, null)).hasSize(1);
    }

    @Test
    void withoutASignInFlowMatKnowsNothingIsAnswered() throws Exception {
        HttpRequest bare = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/units")).build();
        assertThat(http.send(bare, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
        assertThat(call("GET", "/units", null, null).statusCode()).isEqualTo(401);
        // An id that is there and one that is not look the same.
        assertThat(call("GET", "/items/itm_demo_mix_output", null, null).statusCode()).isEqualTo(401);
        assertThat(call("GET", "/items/none", null, null).statusCode()).isEqualTo(401);
    }

    /** Someone taken out of the project is refused with their next request: nothing is remembered from the one before. */
    @Test
    void aRightTakenAwayIsGoneWithTheNextRequest() throws Exception {
        String editor = "ed-" + project.substring(0, 8);
        jdbc.update("insert into flowmat.users(user_id) values (?)", editor);
        jdbc.update("insert into flowmat.project_member(project_member_id,project_id,user_id,project_role) values (?,?,?,'editor')", editor,
            project, editor);
        Map<String, Object> partner = Map.of("projectId", project, "partnerName", "One", "customer", true);
        assertThat(call("POST", "/partners", partner, editor).statusCode()).isEqualTo(200);
        jdbc.update("update flowmat.project_member set project_role='viewer' where user_id=?", editor);
        assertThat(call("POST", "/partners", partner, editor).statusCode()).isEqualTo(403);
        assertThat(call("GET", "/partners?projectId=" + project, null, editor).statusCode()).isEqualTo(200);
        jdbc.update("update flowmat.project_member set member_status='removed' where user_id=?", editor);
        assertThat(call("GET", "/partners?projectId=" + project, null, editor).statusCode()).isEqualTo(403);
    }

    private Map<String, Object> paid(String partner, String on, LocalDate day, String amount) {
        return Map.of("projectId", project, "partnerId", partner, on, day.toString(), "amount", new BigDecimal(amount),
            "method", "bank_transfer", "requestId", UUID.randomUUID().toString());
    }

    private static void same(String expected, JsonNode actual) {
        assertThat(actual.decimalValue()).isEqualByComparingTo(expected);
    }

    private JsonNode send(String method, String path, Object body) throws Exception {
        HttpResponse<String> response = call(method, path, body, DEMO_OWNER);
        JsonNode parsed = mapper.readTree(response.body());
        assertThat(response.statusCode()).as(method + " " + path + ": " + parsed.path("message").asText()).isEqualTo(200);
        return parsed.path("data");
    }

    private HttpResponse<String> call(String method, String path, Object body, String user) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
            .header("Authorization", user == null ? "Bearer nonsense" : "Bearer " + new JwtProvider().generateAccessToken(user)).header("Content-Type", "application/json")
            .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body)))
            .build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpServer flowMat() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool(work -> {
                Thread thread = new Thread(work, "made-up-flowmat");
                thread.setDaemon(true);
                return thread;
            }));
            server.createContext("/", ErpJourneyIntegrationTest::answer);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void answer(HttpExchange exchange) throws IOException {
        try (exchange) {
            for (int waited = 0; hanging && waited < 30; waited++) {
                Thread.sleep(100);
            }
            String path = exchange.getRequestURI().getPath();
            ASKED.add(path);
            String query = exchange.getRequestURI().getQuery();
            MadeUpFlowMat.Answer answer = answers.get(exchange.getRequestHeaders().getFirst("Authorization"), path.substring("/api".length()),
                query == null ? null : query.replace("projectId=", ""));
            byte[] body = answer.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(answer.status(), body.length);
            exchange.getResponseBody().write(body);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
