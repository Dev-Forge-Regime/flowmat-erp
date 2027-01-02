package org.myweb.flowmat.global.security;

import org.springframework.stereotype.Component;

/** Stands in for FlowMat's class of this name, which its tests sign in with. The made-up FlowMat reads the user's id from the token. */
@Component
public class JwtProvider {
    private static final String PREFIX = "made-up.";

    public String generateAccessToken(String userId) {
        return PREFIX + userId;
    }

    /** The user of an {@code Authorization} header, or null when it is not one of these tokens. */
    public static String userOf(String header) {
        String start = "Bearer " + PREFIX;
        return header == null || !header.startsWith(start) ? null : header.substring(start.length());
    }
}
