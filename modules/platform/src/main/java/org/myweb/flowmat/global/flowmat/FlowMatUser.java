package org.myweb.flowmat.global.flowmat;

import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.springframework.stereotype.Component;

/** Who is signed in, from {@code GET /users/me}, and what they may do for every project, from {@code GET /users/me/permissions}. */
@Component
@RequiredArgsConstructor
public class FlowMatUser {
    private final FlowMatClient flowMat;

    private record Me(String userId) {
    }

    private record Permissions(boolean masterData) {
    }

    /** The signed-in user's id. Refuses with 401 when no one is signed in. */
    public String requireUserId() {
        String userId = flowMat.once(Me.class, data -> new Me(data.path("userId").asText("")), "/users/me").userId();
        if (userId.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    /** Whether they look after what every project shares, such as units. */
    public boolean managesMasterData() {
        return flowMat.once(Permissions.class, data -> new Permissions(data.path("canManageMasterData").asBoolean(false)),
            "/users/me/permissions").masterData();
    }
}
