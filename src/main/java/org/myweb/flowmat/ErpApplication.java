package org.myweb.flowmat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** The ERP as a service of its own (docs/adr/ADR-001). Packages keep FlowMat's names so that its changes can still be merged. */
@ConfigurationPropertiesScan
@EnableScheduling
@SpringBootApplication
public class ErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpApplication.class, args);
    }
}
