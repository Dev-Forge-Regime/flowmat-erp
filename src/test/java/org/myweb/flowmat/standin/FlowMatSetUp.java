package org.myweb.flowmat.standin;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.myweb.flowmat.global.response.ApiResponse;
import org.myweb.flowmat.global.security.JwtProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The few FlowMat requests its tests make to set up a project, its time zone, its edition and its members, so that those tests can
 * stay as they were. Only in tests; the service has none of these paths.
 */
@RestController
class FlowMatSetUp {
    private final JdbcTemplate jdbc;
    private final MadeUpFlowMat flowMat;

    FlowMatSetUp(JdbcTemplate jdbc, MadeUpFlowMat flowMat) {
        this.jdbc = jdbc;
        this.flowMat = flowMat;
    }

    @PostMapping("/projects")
    ApiResponse<Map<String, Object>> open(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @RequestBody JsonNode body) {
        String projectId = UUID.randomUUID().toString();
        jdbc.update("insert into flowmat.project(project_id,project_name,owner_id,organization_id) values (?,?,?,?)", projectId,
            body.path("projectName").asText(), JwtProvider.userOf(authorization), "org-" + projectId.substring(0, 8));
        return ApiResponse.ok(Map.of("projectId", projectId));
    }

    @DeleteMapping("/projects/{projectId}")
    ApiResponse<Void> close(@PathVariable String projectId) {
        jdbc.update("update flowmat.project set deleted_yn='Y' where project_id=?", projectId);
        return ApiResponse.ok(null);
    }

    @GetMapping({"/projects/{projectId}", "/projects/{projectId}/edition", "/project-members", "/users/me", "/users/me/permissions"})
    ResponseEntity<String> ask(HttpServletRequest request, @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                               @RequestParam(required = false) String projectId) {
        MadeUpFlowMat.Answer answer = flowMat.get(authorization, request.getRequestURI(), projectId);
        return ResponseEntity.status(answer.status()).contentType(MediaType.APPLICATION_JSON).body(answer.body());
    }

    @GetMapping("/projects/{projectId}/time-zone")
    ApiResponse<Map<String, Object>> zone(@PathVariable String projectId) {
        return ApiResponse.ok(jdbc.queryForMap("select project_id as \"projectId\", time_zone as \"timeZone\", time_zone_version as \"version\" "
            + "from flowmat.project where project_id=?", projectId));
    }

    @PutMapping("/projects/{projectId}/time-zone")
    ApiResponse<Map<String, Object>> zone(@PathVariable String projectId, @RequestBody JsonNode body) {
        jdbc.update("update flowmat.project set time_zone=?, time_zone_version=time_zone_version+1 where project_id=?",
            body.path("timeZone").asText(), projectId);
        return zone(projectId);
    }

    @PutMapping("/projects/{projectId}/edition")
    ApiResponse<Map<String, Object>> edition(@PathVariable String projectId, @RequestBody JsonNode body) {
        jdbc.update("update flowmat.project set erp=?, mes=?, flow=?, edition_version=edition_version+1 where project_id=?",
            body.path("erp").asBoolean(), body.path("mes").asBoolean(), body.path("flow").asBoolean(), projectId);
        return ApiResponse.ok(Map.of("projectId", projectId));
    }

    @PutMapping("/project-members/{memberId}/role")
    ApiResponse<Void> role(@PathVariable String memberId, @RequestBody JsonNode body) {
        jdbc.update("update flowmat.project_member set project_role=? where project_member_id=?", body.path("projectRole").asText(), memberId);
        return ApiResponse.ok(null);
    }

    /** The token is the invite itself. */
    @PostMapping("/project-invites")
    ApiResponse<Map<String, Object>> invite(@RequestBody JsonNode body) {
        return ApiResponse.ok(Map.of("inviteToken", body.path("projectId").asText() + "|" + body.path("projectRole").asText()));
    }

    @PostMapping("/project-invites/accept")
    ApiResponse<Map<String, Object>> accept(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @RequestBody JsonNode body) {
        String[] invite = body.path("inviteToken").asText().split("\\|");
        String user = JwtProvider.userOf(authorization);
        jdbc.update("insert into flowmat.project_member(project_member_id,project_id,user_id,project_role) values (?,?,?,?)",
            UUID.randomUUID().toString(), invite[0], user, invite[1]);
        return ApiResponse.ok(Map.of("userId", user));
    }

    @GetMapping("/notifications")
    ApiResponse<List<Map<String, Object>>> told(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return ApiResponse.ok(jdbc.queryForList("select nfc_id as \"notificationId\", project_id as \"projectId\", nfc_type as \"type\", "
            + "nfc_title as \"title\", nfc_body as \"body\", ref_type as \"refType\", ref_id as \"refId\", false as \"read\", "
            + "created_at::text as \"createdAt\" from flowmat.notification where user_id=? order by created_at desc", JwtProvider.userOf(authorization)));
    }
}
