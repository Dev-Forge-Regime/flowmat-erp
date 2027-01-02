package org.myweb.flowmat.standin;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.myweb.flowmat.global.security.JwtProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The part of FlowMat's public API the ERP asks, with FlowMat's refusals, over the tables of {@code db/flowmat}. Its answers have
 * the fields of FlowMat at {@code 8379baa9}; {@code docs/real-flowmat.md} tells how they are compared with a real one.
 */
@Component
public class MadeUpFlowMat {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public MadeUpFlowMat(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public record Answer(int status, String body) {
    }

    private static final class Refusal extends RuntimeException {
        private final int status;

        Refusal(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    /** What a GET of {@code path}, without {@code /api}, answers. */
    public Answer get(String authorization, String path, String projectIdParameter) {
        try {
            String user = JwtProvider.userOf(authorization);
            if (user == null) {
                throw new Refusal(401, "Authentication is required.");
            }
            return answer(200, data(user, path, projectIdParameter), null);
        } catch (Refusal refusal) {
            return answer(refusal.status, null, refusal.getMessage());
        }
    }

    private Object data(String user, String path, String projectIdParameter) {
        String[] parts = path.substring(1).split("/", -1);
        if (path.equals("/users/me")) {
            return Map.of("userId", user);
        }
        if (path.equals("/users/me/permissions")) {
            boolean all = count("select count(*) from flowmat.users where user_id=? and master_data", user) > 0;
            return Map.of("canManageUsers", all, "canManageTemplates", all, "canManageMasterData", all);
        }
        if (path.equals("/project-members")) {
            readable(user, projectIdParameter);
            return jdbc.queryForList("select project_member_id as \"projectMemberId\", project_id as \"projectId\", user_id as \"userId\", "
                + "project_role as \"projectRole\", member_status as \"memberStatus\" from flowmat.project_member "
                + "where project_id=? and member_status='active' order by created_at", projectIdParameter);
        }
        if (parts.length == 2 && parts[0].equals("projects")) {
            Map<String, Object> project = readable(user, parts[1]);
            Map<String, Object> data = new HashMap<>();
            data.put("projectId", parts[1]);
            data.put("projectName", project.get("project_name"));
            data.put("timeZone", project.get("time_zone"));
            data.put("organizationId", project.get("organization_id"));
            return data;
        }
        if (parts.length == 3 && parts[0].equals("projects") && parts[2].equals("edition")) {
            Map<String, Object> project = readable(user, parts[1]);
            return Map.of("projectId", parts[1], "erp", project.get("erp"), "mes", project.get("mes"), "flow", project.get("flow"),
                "version", project.get("edition_version"));
        }
        throw new Refusal(404, "Resource not found.");
    }

    private Map<String, Object> readable(String user, String projectId) {
        List<Map<String, Object>> found = jdbc.queryForList("select * from flowmat.project where project_id=? and deleted_yn='N'", projectId);
        if (found.isEmpty()) {
            throw new Refusal(404, "Resource not found.");
        }
        if (count("select count(*) from flowmat.project_member where project_id=? and user_id=? and member_status='active'", projectId, user) == 0) {
            throw new Refusal(403, "Project membership is required.");
        }
        return found.get(0);
    }

    private int count(String sql, Object... values) {
        return jdbc.queryForObject(sql, Integer.class, values);
    }

    private Answer answer(int status, Object data, String message) {
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("success", status < 300);
        envelope.put("data", data);
        envelope.put("message", message);
        try {
            return new Answer(status, mapper.writeValueAsString(envelope));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
