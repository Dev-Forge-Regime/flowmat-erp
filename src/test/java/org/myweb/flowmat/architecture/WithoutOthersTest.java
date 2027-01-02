package org.myweb.flowmat.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.myweb.flowmat.domain.inventory.application.publicapi.FlowRuleEngineService;
import org.myweb.flowmat.domain.inventory.application.publicapi.RuleEvaluationContext;
import org.myweb.flowmat.domain.inventory.application.publicapi.RuleTarget;
import org.myweb.flowmat.domain.notification.application.publicapi.NotificationCommand;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** What answers for rules and notifications, which FlowMat keeps, until someone implements them. The tests' own are not used here. */
class WithoutOthersTest {
    private final ApplicationContextRunner service = new ApplicationContextRunner().withUserConfiguration(
        defaults("inventory.application.WithoutRules"), defaults("notification.application.WithoutNotifications"));

    @Test
    void noRuleIsBrokenAndNobodyIsTold() {
        service.run(context -> {
            assertThatCode(() -> context.getBean(FlowRuleEngineService.class).validateRules(
                new RuleEvaluationContext("p", List.of(new RuleTarget("item", "i")), Map.of()))).doesNotThrowAnyException();
            NotificationCommand notifications = context.getBean(NotificationCommand.class);
            assertThat(notifications.tellOnce("u", "p", "type", "title", "body", "ref", "id", "once")).isFalse();
            assertThatCode(() -> {
                notifications.tell("u", "p", "type", "title", "body", "ref", "id");
                notifications.notifyAssignee("u", "actor", "p", "type", "title", "body", "ref", "id");
                notifications.tellSubscribers("p", "topic", Set.of(), "type", "title", "body", "ref", "id");
            }).doesNotThrowAnyException();
        });
    }

    @Test
    void anImplementationIsUsedInstead() {
        FlowRuleEngineService rules = context -> {
        };
        service.withBean("rules", FlowRuleEngineService.class, () -> rules)
            .run(context -> assertThat(context.getBean(FlowRuleEngineService.class)).isSameAs(rules));
    }

    private static Class<?> defaults(String name) {
        try {
            return Class.forName("org.myweb.flowmat.domain." + name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
