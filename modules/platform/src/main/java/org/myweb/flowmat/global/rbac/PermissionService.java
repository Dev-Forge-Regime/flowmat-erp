package org.myweb.flowmat.global.rbac;

import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.myweb.flowmat.global.flowmat.FlowMatUser;
import org.springframework.stereotype.Service;

/** System permissions, which FlowMat keeps. The ERP needs only {@link SystemPermission#MASTER_DATA_MANAGE}; any other is refused. */
@Service
@RequiredArgsConstructor
public class PermissionService {
    private final FlowMatUser user;

    public void require(SystemPermission permission) {
        if (!hasPermission(permission)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Permission required: " + permission.getCode());
        }
    }

    public boolean hasPermission(SystemPermission permission) {
        return permission == SystemPermission.MASTER_DATA_MANAGE && user.managesMasterData();
    }
}
