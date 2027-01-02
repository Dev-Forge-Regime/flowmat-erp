package org.myweb.flowmat.screens;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

class ScreensConfigTest {
    @TempDir private Path folder;
    private MockMvc mvc;

    @EnableWebMvc
    static class Mvc {
    }

    @BeforeEach
    void build() throws Exception {
        Files.writeString(folder.resolve("index.html"), "the page");
        Files.writeString(Files.createDirectory(folder.resolve("assets")).resolve("a-1.js"), "script");
        Files.writeString(folder.getParent().resolve("secret.txt"), "secret");
        var context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("image", Map.of("erp.screens", folder.toString())));
        context.register(Mvc.class, ScreensConfig.class);
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void anAddressOfAScreenGetsThePageAskedForAgainEachTime() throws Exception {
        mvc.perform(get("/erp/")).andExpect(status().isOk()).andExpect(forwardedUrl("/erp/index.html"));
        for (String path : new String[] {"/erp/projects/p/overview", "/erp/index.html"}) {
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().string("the page"))
                .andExpect(header().string("Cache-Control", "no-cache"));
        }
    }

    @Test
    void builtFilesAreKeptAndAMissingOneIsNotThePage() throws Exception {
        mvc.perform(get("/erp/assets/a-1.js")).andExpect(status().isOk()).andExpect(content().string("script"))
            .andExpect(header().string("Cache-Control", containsString("immutable")));
        mvc.perform(get("/erp/assets/none.js")).andExpect(status().isNotFound());
        mvc.perform(get("/erp/none.svg")).andExpect(status().isNotFound());
        mvc.perform(get("/erp/../secret.txt")).andExpect(status().isNotFound());
    }
}
