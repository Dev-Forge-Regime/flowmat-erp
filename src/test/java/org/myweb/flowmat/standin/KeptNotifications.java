package org.myweb.flowmat.standin;

import java.util.Set;
import java.util.UUID;
import org.myweb.flowmat.domain.notification.application.publicapi.NotificationCommand;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Keeps what the modules want people told, as FlowMat would, so that its tests still prove who is told what. The service itself has
 * no such implementation yet and tells nobody.
 */
@Component
class KeptNotifications implements NotificationCommand {
    private final JdbcTemplate jdbc;

    KeptNotifications(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void notifyAssignee(String userId, String actorId, String projectId, String type, String title, String body, String refType,
                               String refId) {
        if (userId != null && !userId.equals(actorId)) {
            tell(userId, projectId, type, title, body, refType, refId);
        }
    }

    @Override
    public void tell(String userId, String projectId, String type, String title, String body, String refType, String refId) {
        keep(userId, projectId, type, title, body, refType, refId, null);
    }

    @Override
    public void tellSubscribers(String projectId, String topic, Set<String> alreadyTold, String type, String title, String body,
                                String refType, String refId) {
        // FlowMat keeps the subscriptions.
    }

    @Override
    public boolean tellOnce(String userId, String projectId, String type, String title, String body, String refType, String refId,
                            String dedupeKey) {
        if (jdbc.queryForObject("select count(*) from flowmat.notification where user_id=? and dedupe_key=?", Integer.class, userId, dedupeKey) > 0) {
            return false;
        }
        keep(userId, projectId, type, title, body, refType, refId, dedupeKey);
        return true;
    }

    private void keep(String userId, String projectId, String type, String title, String body, String refType, String refId, String key) {
        jdbc.update("insert into flowmat.notification(nfc_id,user_id,project_id,nfc_type,nfc_title,nfc_body,ref_type,ref_id,dedupe_key) "
            + "values (?,?,?,?,?,?,?,?,?)", UUID.randomUUID().toString(), userId, projectId, type, title, body, refType, refId, key);
    }
}
