package org.myweb.flowmat.domain.inventory.application.publicapi;

/**
 * Rules a project puts on its stock, asked before a stock record is made, changed or deleted; a broken one refuses. Inventory owns
 * the interface and whoever keeps the rules implements it.
 */
public interface FlowRuleEngineService {

    void validateRules(RuleEvaluationContext context);
}
