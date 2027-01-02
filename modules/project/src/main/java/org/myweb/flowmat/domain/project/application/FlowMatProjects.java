package org.myweb.flowmat.domain.project.application;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.domain.project.application.publicapi.EditionModule;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.myweb.flowmat.global.flowmat.FlowMatClient;
import org.springframework.stereotype.Component;

/**
 * What FlowMat says about a project, as the caller and asked once for a request: {@code GET /projects/{id}}, which it refuses to
 * someone who is not in the project, {@code GET /project-members} and {@code GET /projects/{id}/edition}. Members' names are not
 * kept.
 */
@Component
@RequiredArgsConstructor
class FlowMatProjects {
    static final String OWNER = "owner";

    private final FlowMatClient flowMat;

    record Facts(ZoneId zone, String organizationId) {
    }

    /** The active members' roles in lowercase by user id, in the order they joined. */
    record Members(Map<String, String> roles) {
        Optional<String> roleOf(String userId) {
            return Optional.ofNullable(userId == null ? null : roles.get(userId));
        }
    }

    record Edition(boolean erp, boolean mes, boolean flow) {
        boolean on(EditionModule module) {
            return switch (module) {
                case ERP -> erp;
                case MES -> mes;
                case FLOW -> flow;
            };
        }
    }

    /** Refuses with 404 for a project that is not there and 403 for one the caller is not in. */
    Facts facts(String projectId) {
        return flowMat.once(Facts.class, FlowMatProjects::readFacts, "/projects/{projectId}", known(projectId));
    }

    Members members(String projectId) {
        return flowMat.once(Members.class, FlowMatProjects::readMembers, "/project-members?projectId={projectId}", known(projectId));
    }

    Edition edition(String projectId) {
        return flowMat.once(Edition.class, data -> new Edition(data.path("erp").asBoolean(false), data.path("mes").asBoolean(false),
            data.path("flow").asBoolean(false)), "/projects/{projectId}/edition", known(projectId));
    }

    private static String known(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return projectId;
    }

    private static Facts readFacts(JsonNode data) {
        try {
            return new Facts(ZoneId.of(data.path("timeZone").asText("")), data.path("organizationId").asText(null));
        } catch (DateTimeException e) {
            // A day worked out in another zone would be a wrong date on an invoice.
            throw new BusinessException(ErrorCode.BAD_GATEWAY);
        }
    }

    private static Members readMembers(JsonNode data) {
        Map<String, String> roles = new LinkedHashMap<>();
        for (JsonNode one : data) {
            String userId = one.path("userId").asText("");
            if (!userId.isBlank() && "active".equalsIgnoreCase(one.path("memberStatus").asText(""))) {
                roles.put(userId, one.path("projectRole").asText("").trim().toLowerCase(Locale.ROOT));
            }
        }
        return new Members(roles);
    }
}
