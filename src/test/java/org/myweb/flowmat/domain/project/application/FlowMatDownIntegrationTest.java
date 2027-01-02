package org.myweb.flowmat.domain.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.myweb.flowmat.IntegrationTestSupport;
import org.myweb.flowmat.domain.inventory.api.dto.request.InventoryCountRequest;
import org.myweb.flowmat.domain.inventory.application.InventoryCountService;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.myweb.flowmat.global.security.JwtProvider;
import org.myweb.flowmat.standin.InProcessFlowMat;
import org.myweb.flowmat.standin.SignedIn;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Where the project is known from and when FlowMat is asked, with FlowMat down for projects. That every write is refused then and
 * changes nothing is in {@code ProjectWriteIsolationSweepIntegrationTest}.
 */
@AutoConfigureMockMvc
class FlowMatDownIntegrationTest extends IntegrationTestSupport {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private InProcessFlowMat flowMat;
    @Autowired private ProjectPreparation preparation;
    @Autowired private FlowMatProjects projects;
    @Autowired private InventoryCountService counts;
    private String stock;

    @BeforeEach
    void stock() throws Exception {
        var response = mvc.perform(post("/inventories").header("Authorization", "Bearer " + new JwtProvider().generateAccessToken(DEMO_OWNER))
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(Map.of("projectId", DEMO_PROJECT, "itemId",
                "itm_demo_mix_output", "quantity", 10, "location", "DOWN-" + UUID.randomUUID().toString().substring(0, 8))))).andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        stock = mapper.readTree(response.getContentAsString()).path("data").path("inventoryId").asText();
    }

    @AfterEach
    void up() {
        flowMat.downFrom(null);
        RequestContextHolder.resetRequestAttributes();
    }

    /** No endpoint takes a body like this yet: the lines are read only when nothing else names a project. */
    @Test
    void anIdOnlyInALineOfTheBodyIsAskedAboutBeforehandAndItsRefusalIsKept() {
        JsonNode body = mapper.valueToTree(Map.of("note", "x", "lines", List.of(Map.of("inventoryId", stock, "quantity", 1))));
        flowMat.downFrom("/project");
        SignedIn.as(DEMO_OWNER);
        assertThat(preparation.afterBodyRead(body, null, null, null, null)).isSameAs(body);
        // FlowMat is back, yet this request still has the refusal: it was asked before the service and is not asked again.
        flowMat.downFrom(null);
        assertThat(refusal(() -> projects.facts(DEMO_PROJECT))).isEqualTo(ErrorCode.BAD_GATEWAY);

        SignedIn.as(DEMO_OWNER);
        preparation.afterBodyRead(body, null, null, null, null);
        flowMat.downFrom("/project");
        assertThat(projects.facts(DEMO_PROJECT)).isNotNull();
        assertThat(projects.members(DEMO_PROJECT).roleOf(DEMO_OWNER)).contains("owner");
    }

    /** The service called with nothing asked beforehand, as with an id the preparation does not know. */
    @Test
    void askedLateTheServiceIsRefusedAndItsTransactionLeavesNothing() {
        int movements = movements();
        InventoryCountRequest count = new InventoryCountRequest(DEMO_PROJECT, UUID.randomUUID().toString(), null,
            List.of(new InventoryCountRequest.Line(stock, new BigDecimal("3"), null)));
        flowMat.downFrom("/project");
        SignedIn.as(DEMO_OWNER);
        assertThat(refusal(() -> counts.count(count))).isEqualTo(ErrorCode.BAD_GATEWAY);
        assertThat(movements()).isEqualTo(movements);
        assertThat(quantity()).isEqualByComparingTo("10");

        flowMat.downFrom(null);
        SignedIn.as(DEMO_OWNER);
        counts.count(count);
        assertThat(quantity()).isEqualByComparingTo("3");
    }

    private int movements() {
        return jdbc.queryForObject("select count(*) from inventory_transaction", Integer.class);
    }

    private BigDecimal quantity() {
        return jdbc.queryForObject("select quantity from inventory where inventory_id=?", BigDecimal.class, stock);
    }

    private static ErrorCode refusal(Runnable work) {
        return catchThrowableOfType(BusinessException.class, work::run).getErrorCode();
    }
}
