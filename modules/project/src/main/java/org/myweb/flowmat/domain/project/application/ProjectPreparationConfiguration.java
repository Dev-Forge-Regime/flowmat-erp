package org.myweb.flowmat.domain.project.application;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
class ProjectPreparationConfiguration implements WebMvcConfigurer {
    private final ProjectPreparation preparation;

    /** After the interceptor that notes which module took the request, which decides whether the edition is asked. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(preparation).order(Ordered.LOWEST_PRECEDENCE);
    }
}
