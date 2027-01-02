package org.myweb.flowmat.standin;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Takes the FlowMat client's requests to {@link MadeUpFlowMat} without a network. Asking inside a transaction fails the test: the
 * real one is asked over the network, and a slow answer would hold a connection and perhaps a lock.
 */
@Primary
@Component
@Profile("!over-http")
public class InProcessFlowMat implements ClientHttpRequestFactory {
    private final MadeUpFlowMat flowMat;
    private volatile String downFrom;

    InProcessFlowMat(MadeUpFlowMat flowMat) {
        this.flowMat = flowMat;
    }

    /** FlowMat does not answer for paths that start with this until it is null again; {@code /} is all of them. */
    public void downFrom(String path) {
        this.downFrom = path;
    }

    @Override
    public ClientHttpRequest createRequest(URI uri, HttpMethod method) {
        return new MockClientHttpRequest(method, uri) {
            @Override
            protected ClientHttpResponse executeInternal() throws IOException {
                if (TransactionSynchronizationManager.isActualTransactionActive() && !SignedIn.direct()) {
                    throw new IllegalStateException("FlowMat was asked " + uri + " inside a transaction.");
                }
                String from = downFrom;
                if (from != null && uri.getPath().startsWith("/api" + from)) {
                    throw new IOException("FlowMat is down.");
                }
                UriComponents asked = UriComponentsBuilder.fromUri(uri).build();
                String projectId = asked.getQueryParams().getFirst("projectId");
                MadeUpFlowMat.Answer answer = flowMat.get(getHeaders().getFirst(HttpHeaders.AUTHORIZATION),
                    uri.getPath().substring("/api".length()),
                    projectId == null ? null : java.net.URLDecoder.decode(projectId, StandardCharsets.UTF_8));
                MockClientHttpResponse response = new MockClientHttpResponse(answer.body().getBytes(StandardCharsets.UTF_8),
                    HttpStatusCode.valueOf(answer.status()));
                response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                return response;
            }
        };
    }
}
