package org.myweb.flowmat.screens;

import java.io.IOException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serves the built screens from the folder {@code erp.screens} names, as the image does (Dockerfile). Without one this service answers
 * its API only. The whole service is under /api, so the screens are at /api/erp/ here, and the proxy shows them at /erp/
 * (docs/install.md).
 */
@Configuration
@ConditionalOnExpression("!'${erp.screens:}'.isBlank()")
public class ScreensConfig implements WebMvcConfigurer {
    private final String folder;

    public ScreensConfig(@Value("${erp.screens}") String folder) {
        this.folder = "file:" + (folder.endsWith("/") ? folder : folder + "/");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/erp/").setViewName("forward:/erp/index.html");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Built files have their content in their names and never change; the page itself is asked for again after an upgrade.
        registry.addResourceHandler("/erp/assets/**").addResourceLocations(folder + "assets/")
            .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).immutable());
        registry.addResourceHandler("/erp/**").addResourceLocations(folder).setCacheControl(CacheControl.noCache())
            .resourceChain(false).addResolver(new PageForScreens());
    }

    /** A file that is there, or the page for an address such as /projects/p/overview, which the page itself understands. */
    private static final class PageForScreens extends PathResourceResolver {

        @Override
        protected Resource getResource(String path, Resource location) throws IOException {
            Resource file = super.getResource(path, location);
            return file != null ? file : path.substring(path.lastIndexOf('/') + 1).contains(".") ? null : super.getResource("index.html", location);
        }
    }
}
