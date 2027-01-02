package org.myweb.flowmat.global.flowmat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Asks FlowMat's public HTTP API as the caller: the caller's token goes with every request, so FlowMat applies its own access
 * rules. FlowMat's 401, 403 and 404 come back as the same refusals; anything else it answers, or no answer, is a 502. An answer
 * or a refusal is kept for the rest of the request and no longer, so a right that was taken away is gone with the next one.
 */
@Slf4j
@Component
public class FlowMatClient {
    private final RestClient rest;
    private final ObjectMapper mapper;

    public FlowMatClient(ClientHttpRequestFactory flowMatTransport, ObjectMapper mapper, @Value("${flowmat.api.base-url}") String baseUrl) {
        this.rest = RestClient.builder().baseUrl(baseUrl).requestFactory(flowMatTransport).build();
        this.mapper = mapper;
    }

    /** What {@code read} makes of the {@code data} of FlowMat's answer to a GET; asked once for a request. */
    public <T> T once(Class<T> type, Function<JsonNode, T> read, String uriTemplate, Object... variables) {
        String key = FlowMatClient.class.getName() + " " + type.getName() + " " + uriTemplate + " " + String.join(" ", names(variables));
        Object known = CallerToken.remembered(key);
        if (known instanceof BusinessException refusal) {
            throw new BusinessException(refusal.getErrorCode(), refusal.getMessage());
        }
        if (type.isInstance(known)) {
            return type.cast(known);
        }
        try {
            T answer = read.apply(get(uriTemplate, variables));
            CallerToken.remember(key, answer);
            return answer;
        } catch (BusinessException refusal) {
            CallerToken.remember(key, refusal);
            throw refusal;
        }
    }

    private JsonNode get(String uriTemplate, Object... variables) {
        String token = CallerToken.current().orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            // ProjectPreparation asks before the service starts. Something it does not know holds a connection while FlowMat answers.
            log.warn("FlowMat is asked GET {} inside a transaction", uriTemplate);
        }
        String body;
        try {
            body = rest.get().uri(uriTemplate, variables).header(HttpHeaders.AUTHORIZATION, token).accept(MediaType.APPLICATION_JSON)
                .retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            throw refusal(e, uriTemplate);
        } catch (RestClientException e) {
            log.warn("FlowMat did not answer GET {}: {}", uriTemplate, e.getMessage());
            throw new BusinessException(ErrorCode.BAD_GATEWAY);
        }
        JsonNode data = envelope(body).path("data");
        if (data.isMissingNode() || data.isNull()) {
            log.warn("FlowMat answered GET {} with something other than its envelope", uriTemplate);
            throw new BusinessException(ErrorCode.BAD_GATEWAY);
        }
        return data;
    }

    private BusinessException refusal(RestClientResponseException e, String uriTemplate) {
        String message = envelope(e.getResponseBodyAsString()).path("message").asText("");
        ErrorCode code = switch (e.getStatusCode().value()) {
            case 401 -> ErrorCode.UNAUTHORIZED;
            case 403 -> ErrorCode.FORBIDDEN;
            case 404 -> ErrorCode.NOT_FOUND;
            default -> ErrorCode.BAD_GATEWAY;
        };
        if (code == ErrorCode.BAD_GATEWAY) {
            log.warn("FlowMat answered GET {} with {}", uriTemplate, e.getStatusCode().value());
            return new BusinessException(code);
        }
        return new BusinessException(code, message.isBlank() ? code.getMessage() : message);
    }

    private JsonNode envelope(String body) {
        try {
            JsonNode read = body == null ? null : mapper.readTree(body);
            return read == null ? mapper.missingNode() : read;
        } catch (JsonProcessingException e) {
            return mapper.missingNode();
        }
    }

    private static String[] names(Object[] variables) {
        String[] names = new String[variables.length];
        for (int i = 0; i < variables.length; i++) {
            names[i] = String.valueOf(variables[i]);
        }
        return names;
    }
}
