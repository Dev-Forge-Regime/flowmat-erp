package org.myweb.flowmat.global.flowmat;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The caller's FlowMat sign-in, as the {@code Authorization} header the request came with. This service does not check the token
 * itself: it sends it on to FlowMat, which answers who the caller is and what they may do.
 */
public final class CallerToken {

    private CallerToken() {
    }

    /** The current request's {@code Authorization: Bearer ...} header, or empty outside a request or without one. */
    public static Optional<String> current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet)) {
            return Optional.empty();
        }
        HttpServletRequest request = servlet.getRequest();
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7) || header.substring(7).isBlank()) {
            return Optional.empty();
        }
        return Optional.of(header.trim());
    }

    /**
     * Whether there is someone to ask FlowMat as. Not so for work of the service's own, such as a sweep; a request without a sign-in
     * is refused before it reaches a service.
     */
    public static boolean present() {
        return current().isPresent();
    }

    static Object remembered(String key) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes == null ? null : attributes.getAttribute(key, RequestAttributes.SCOPE_REQUEST);
    }

    static void remember(String key, Object value) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            attributes.setAttribute(key, value, RequestAttributes.SCOPE_REQUEST);
        }
    }
}
