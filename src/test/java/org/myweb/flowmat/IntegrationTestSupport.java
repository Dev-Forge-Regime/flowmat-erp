package org.myweb.flowmat;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Shared base for tests that boot the whole service against a throwaway Postgres and a made-up FlowMat
 * ({@code org.myweb.flowmat.standin}).
 *
 * <p>The container is started once per JVM and every subclass uses identical Spring properties, so the application context is built
 * once and reused across test classes.
 */
@ActiveProfiles("test")
@SpringBootTest(properties = {
    "spring.jpa.hibernate.ddl-auto=validate",
    "flowmat.api.base-url=http://flowmat.invalid/api",
})
public abstract class IntegrationTestSupport {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    static {
        POSTGRES.start();
    }

    /** Seeded by db/flowmat. */
    protected static final String DEMO_OWNER = "demo-owner";
    protected static final String DEMO_PROJECT = "prj_demo_main";
}
