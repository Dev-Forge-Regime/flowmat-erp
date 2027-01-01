package org.myweb.flowmat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.myweb.flowmat.domain.project.application.publicapi.ProjectCalendarQuery;
import org.myweb.flowmat.global.security.JwtProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** ERP with no MES and no flow engine: one purchase received and paid for, one order shipped, invoiced and collected. */
@AutoConfigureMockMvc
class ErpAloneJourneyIntegrationTest extends IntegrationTestSupport {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private JwtProvider jwt;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProjectCalendarQuery calendar;
    @Autowired private ApplicationContext application;

    @Test
    void noOtherProductIsHere() {
        assertThat(application.getBeanDefinitionNames()).isNotEmpty();
        for (String context : List.of("production", "quality", "workflow", "flowrun", "workforce", "crm", "connector", "integration")) {
            assertThat(getClass().getClassLoader().getResource("org/myweb/flowmat/domain/" + context)).as(context).isNull();
        }
        assertThat(jdbc.queryForList("select tablename from pg_tables where schemaname = 'public'", String.class))
            .contains("inventory", "sales_order").doesNotContain("work_order", "production_run", "stock_allocation", "nonconformity", "workflow");
    }

    @Test
    void whatIsBoughtIsSoldAndCollected() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String project = send(post("/projects"), Map.of("projectName", "Alone " + tag, "ownerId", DEMO_OWNER)).path("projectId").asText();
        LocalDate today = calendar.today(project);
        send(put("/billing-profiles/" + project), Map.of("companyName", "Alone " + tag, "businessNumber", "123-45-67891"));
        String mill = send(post("/partners"), Map.of("projectId", project, "partnerName", "Mill " + tag, "customer", false, "supplier", true))
            .path("partnerId").asText();
        String bakery = send(post("/partners"), Map.of("projectId", project, "partnerName", "Bakery " + tag, "customer", true))
            .path("partnerId").asText();
        String flour = send(post("/items"), Map.of("projectId", project, "itemCode", "AL-" + tag, "itemName", "flour " + tag,
            "itemType", "raw_material", "unitId", "unit_kg")).path("itemId").asText();

        // Bought: 10 kg at 800, received, invoiced with tax and paid.
        JsonNode draft = send(post("/purchase-orders"), Map.of("projectId", project, "supplierName", "Mill " + tag,
            "lines", List.of(Map.of("itemId", flour, "quantity", 10, "unitPrice", 800))));
        String purchase = "/purchase-orders/" + draft.path("purchaseOrderId").asText();
        send(post(purchase + "/order"), null);
        JsonNode received = send(post(purchase + "/receipts"), Map.of("requestId", UUID.randomUUID().toString(), "lines",
            List.of(Map.of("lineId", draft.path("lines").get(0).path("lineId").asText(), "quantity", 10, "location", "RM"))));
        assertThat(received.path("status").asText()).isEqualTo("received");
        String stock = received.path("receipts").get(0).path("inventoryId").asText();
        Map<String, Object> bill = new HashMap<>(Map.of("projectId", project, "partnerId", mill, "receiptIds",
            List.of(received.path("receipts").get(0).path("receiptId").asText()), "issueDate", today.toString(), "taxType", "taxable",
            "requestId", UUID.randomUUID().toString()));
        JsonNode purchaseInvoice = send(post("/purchase-invoices"), bill);
        same("8800", purchaseInvoice.path("totalAmount"));
        send(post("/supplier-payments"), paid(project, mill, "paidOn", today, "8800"));
        same("0", send(get("/purchase-invoices/" + purchaseInvoice.path("invoiceId").asText()), null).path("balance"));

        // Sold: 4 kg at 1,500, shipped from what was received, invoiced and collected.
        JsonNode order = send(post("/sales-orders"), Map.of("projectId", project, "partnerId", bakery, "orderDate", today.toString(),
            "lines", List.of(Map.of("itemId", flour, "quantity", 4, "unitPrice", 1500))));
        String orderId = order.path("salesOrderId").asText();
        JsonNode confirmed = send(post("/sales-orders/" + orderId + "/confirm"), Map.of("expectedVersion", 0));
        assertThat(confirmed.path("lines").get(0).path("workOrders")).isEmpty();
        JsonNode shipment = send(post("/sales-shipments"), Map.of("salesOrderId", orderId, "shippedOn", today.toString(),
            "requestId", UUID.randomUUID().toString(), "lines", List.of(Map.of("orderLineId",
                order.path("lines").get(0).path("lineId").asText(), "inventoryId", stock, "quantity", 4))));
        JsonNode invoice = send(post("/sales-invoices"), Map.of("projectId", project, "partnerId", bakery, "shipmentIds",
            List.of(shipment.path("shipmentId").asText()), "issueDate", today.toString(), "taxType", "taxable",
            "requestId", UUID.randomUUID().toString()));
        same("6600", invoice.path("totalAmount"));
        send(post("/customer-payments"), paid(project, bakery, "receivedOn", today, "6600"));
        same("0", send(get("/sales-invoices/" + invoice.path("invoiceId").asText()), null).path("balance"));

        // The stock left is what the ledger adds up to.
        same("6", send(get("/inventories/" + stock), null).path("quantity"));
        assertThat(jdbc.queryForObject("select sum(quantity_delta) from inventory_transaction where inventory_id = ?", BigDecimal.class, stock))
            .isEqualByComparingTo("6");
    }

    private static Map<String, Object> paid(String project, String partner, String on, LocalDate day, String amount) {
        return Map.of("projectId", project, "partnerId", partner, on, day.toString(), "amount", new BigDecimal(amount),
            "method", "bank_transfer", "requestId", UUID.randomUUID().toString());
    }

    private static void same(String expected, JsonNode actual) {
        assertThat(actual.decimalValue()).isEqualByComparingTo(expected);
    }

    private JsonNode send(MockHttpServletRequestBuilder request, Object body) throws Exception {
        request.header("Authorization", "Bearer " + jwt.generateAccessToken(DEMO_OWNER));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body));
        }
        var response = mvc.perform(request).andReturn().getResponse();
        JsonNode parsed = mapper.readTree(response.getContentAsString());
        assertThat(response.getStatus()).as(parsed.path("message").asText()).isEqualTo(200);
        return parsed.path("data");
    }
}
