package org.myweb.flowmat.global.flowmat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** The client against a server that answers as FlowMat's API does ({@code {success, data, message}}), and as it should not. */
class FlowMatClientTest {
    private final List<String> asked = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String body = "{\"data\":{\"name\":\"kim\"}}";
    private HttpServer server;
    private FlowMatClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            asked.add(exchange.getRequestHeaders().getFirst("Authorization") + " " + exchange.getRequestURI());
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        client = new FlowMatClient(new FlowMatTransportConfiguration().flowMatTransport(Duration.ofSeconds(1), Duration.ofSeconds(1)),
            new ObjectMapper(), "http://127.0.0.1:" + server.getAddress().getPort() + "/api");
        signIn("Bearer token-of-kim");
    }

    @AfterEach
    void stop() {
        server.stop(0);
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void anAnswerIsAskedOnceForARequestAndAsTheCaller() {
        assertThat(name("p1")).isEqualTo("kim");
        assertThat(name("p1")).isEqualTo("kim");
        assertThat(asked).containsExactly("Bearer token-of-kim /api/projects/p1");
        signIn("Bearer token-of-lee");
        name("p1");
        assertThat(asked).hasSize(2).last().isEqualTo("Bearer token-of-lee /api/projects/p1");
    }

    @Test
    void anIdCannotLeadToAnotherPath() {
        name("../users/me?x=1#");
        assertThat(asked).containsExactly("Bearer token-of-kim /api/projects/..%2Fusers%2Fme%3Fx%3D1%23");
    }

    @ParameterizedTest
    @CsvSource({"401,UNAUTHORIZED", "403,FORBIDDEN", "404,NOT_FOUND", "400,BAD_GATEWAY", "429,BAD_GATEWAY", "500,BAD_GATEWAY", "503,BAD_GATEWAY"})
    void refusalsStayRefusalsAndAreAskedOnceToo(int answered, ErrorCode expected) {
        status = answered;
        body = "{\"message\":\"No.\"}";
        BusinessException first = refusal();
        assertThat(first.getErrorCode()).isEqualTo(expected);
        assertThat(first.getMessage()).isEqualTo(expected == ErrorCode.BAD_GATEWAY ? new BusinessException(expected).getMessage() : "No.");
        assertThat(refusal().getErrorCode()).isEqualTo(expected);
        assertThat(asked).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "<html>", "[]", "{}", "{\"data\":null}"})
    void anAnswerThatIsNotFlowMatsIsNoAnswer(String odd) {
        body = odd;
        assertThat(refusal().getErrorCode()).isEqualTo(ErrorCode.BAD_GATEWAY);
    }

    @Test
    void noAnswerIsARefusal() {
        server.stop(0);
        assertThat(refusal().getErrorCode()).isEqualTo(ErrorCode.BAD_GATEWAY);
    }

    @Test
    void nobodyIsAskedAboutWithoutASignIn() {
        signIn(null);
        assertThat(refusal().getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        RequestContextHolder.resetRequestAttributes();
        assertThat(refusal().getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(asked).isEmpty();
    }

    private String name(String id) {
        return client.once(String.class, (JsonNode data) -> data.path("name").asText(), "/projects/{projectId}", id);
    }

    private BusinessException refusal() {
        return catchThrowableOfType(BusinessException.class, () -> name("p1"));
    }

    private static void signIn(String header) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (header != null) {
            request.addHeader("Authorization", header);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
