package org.myweb.flowmat.domain.inventory.application;

import org.myweb.flowmat.domain.inventory.application.publicapi.FlowRuleEngineService;
import org.myweb.flowmat.domain.inventory.application.publicapi.RuleEvaluationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Fallback;

/** No rules on stock: FlowMat keeps the rule engine (docs/adr/ADR-001). Gives way to an implementation that has some. */
@Configuration
class WithoutRules {

    @Bean
    @Fallback
    FlowRuleEngineService noRules() {
        return new FlowRuleEngineService() {
            @Override
            public void validateRules(RuleEvaluationContext context) {
                // No rules, so none is broken.
            }
        };
    }
}
