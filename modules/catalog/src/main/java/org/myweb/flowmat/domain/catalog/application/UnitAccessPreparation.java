package org.myweb.flowmat.domain.catalog.application;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.global.rbac.PermissionService;
import org.myweb.flowmat.global.rbac.SystemPermission;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Units belong to no project, so changing them takes a system permission. FlowMat is asked for it before {@link UnitServiceImpl}
 * starts its transaction; someone without it is refused here, as the service does before anything else.
 */
@Configuration
@RequiredArgsConstructor
class UnitAccessPreparation implements HandlerInterceptor, WebMvcConfigurer {
    private final PermissionService permissions;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/units", "/units/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!HttpMethod.GET.matches(request.getMethod()) && !HttpMethod.HEAD.matches(request.getMethod())) {
            permissions.require(SystemPermission.MASTER_DATA_MANAGE);
        }
        return true;
    }
}
