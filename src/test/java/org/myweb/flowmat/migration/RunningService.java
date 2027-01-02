package org.myweb.flowmat.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.myweb.flowmat.ErpApplication;
import org.myweb.flowmat.global.security.JwtProvider;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** The whole service on a database of the test's choosing, asked over HTTP by the demo owner; FlowMat is the made-up one. */
final class RunningService implements AutoCloseable {
    static final String OWNER = "demo-owner";

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ConfigurableApplicationContext context;
    private final String base;

    /** @param migrate whether Flyway runs; not on FlowMat's own tables */
    RunningService(String url, String user, String password, boolean migrate) {
        context = new SpringApplicationBuilder(ErpApplication.class).profiles("test").run("--server.port=0", "--spring.datasource.url=" + url,
            "--spring.datasource.username=" + user, "--spring.datasource.password=" + password, "--spring.flyway.enabled=" + migrate,
            "--spring.jpa.hibernate.ddl-auto=validate", "--flowmat.api.base-url=http://flowmat.invalid/api");
        base = "http://127.0.0.1:" + context.getEnvironment().getProperty("local.server.port") + "/api";
    }

    JsonNode get(String path) {
        return send("GET", path, null, 200);
    }

    JsonNode post(String path, Object body) {
        return send("POST", path, body, 200);
    }

    JsonNode put(String path, Object body) {
        return send("PUT", path, body, 200);
    }

    /** The answer's data, or its message when it is a refusal. */
    JsonNode send(String method, String path, Object body, int status) {
        try {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base + path))
                .header("Authorization", "Bearer " + new JwtProvider().generateAccessToken(OWNER)).header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body)))
                .build(), HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).as(method + " " + path + " " + body + ": " + response.body()).isEqualTo(status);
            JsonNode parsed = mapper.readTree(response.body());
            return status == 200 ? parsed.path("data") : parsed.path("message");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        context.close();
    }
}
