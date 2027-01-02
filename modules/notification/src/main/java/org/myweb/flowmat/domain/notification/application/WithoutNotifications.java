package org.myweb.flowmat.domain.notification.application;

import java.util.Set;
import org.myweb.flowmat.domain.notification.application.publicapi.NotificationCommand;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Fallback;

/**
 * Tells nobody anything: FlowMat keeps the notifications and has no API that takes one (docs/adr/ADR-001). Gives way to an
 * implementation that does.
 */
@Configuration
class WithoutNotifications {

    @Bean
    @Fallback
    NotificationCommand noNotifications() {
        return new NotificationCommand() {
            @Override
            public void notifyAssignee(String userId, String actorId, String projectId, String type, String title, String body,
                                       String refType, String refId) {
                // Nobody is told.
            }

            @Override
            public void tell(String userId, String projectId, String type, String title, String body, String refType, String refId) {
                // Nobody is told.
            }

            @Override
            public void tellSubscribers(String projectId, String topic, Set<String> alreadyTold, String type, String title, String body,
                                        String refType, String refId) {
                // Nobody is told.
            }

            @Override
            public boolean tellOnce(String userId, String projectId, String type, String title, String body, String refType,
                                    String refId, String dedupeKey) {
                return false;
            }
        };
    }
}
