package org.myweb.flowmat.standin;

import jakarta.servlet.http.HttpServletRequest;
import org.myweb.flowmat.global.security.JwtProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Makes the current thread someone's request, for a test that calls a service itself. No web layer asked FlowMat beforehand, so
 * such a request may ask inside the service's transaction.
 */
public final class SignedIn {
    private static final String DIRECT = SignedIn.class.getName();

    private SignedIn() {
    }

    public static void as(String userId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + new JwtProvider().generateAccessToken(userId));
        mayAskInATransaction(request);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    static void mayAskInATransaction(HttpServletRequest request) {
        request.setAttribute(DIRECT, true);
    }

    static boolean direct() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
            && attributes.getRequest().getAttribute(DIRECT) != null;
    }
}
