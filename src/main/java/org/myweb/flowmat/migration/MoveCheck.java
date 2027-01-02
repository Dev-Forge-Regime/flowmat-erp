package org.myweb.flowmat.migration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What keeps a project in FlowMat for now (docs/adr/ADR-001, "Who has to wait"), and what stays behind when it goes. */
final class MoveCheck {
    private record Use(String what, String table, String where) {
    }

    private static final Map<String, List<Use>> WAITS = new LinkedHashMap<>();
    private static final List<Use> STAYS = List.of(
        new Use("켜져 있는 흐름 규칙: 새 서비스는 재고에 규칙을 적용하지 않는다", "flow_rule", "enabled_yn = 'Y' and deleted_yn = 'N'"),
        new Use("부적합: FlowMat에 남는다. 공급처 반품에는 그 번호만 남는다", "nonconformity", "true"),
        new Use("FlowMat이 아직 보내지 않은 알림: FlowMat이 보낸다", "outbox_event", "status <> 'delivered'"));

    static {
        WAITS.put("생산을 쓴다", List.of(
            new Use("작업지시", "work_order", "true"),
            new Use("생산 실행", "production_run", "true"),
            new Use("작업지시의 재고 할당", "stock_allocation", "true"),
            new Use("생산에서 나온 LOT", "lot_master", "production_run_id is not null"),
            new Use("생산이 남긴 LOT 계보", "lot_trace", "production_run_id is not null or process_id is not null")));
        WAITS.put("입고 LOT 검사를 쓴다", List.of(
            new Use("검사를 마쳐야 LOT을 쓰는 품목", "item", "lot_release_required_yn = 'Y' and deleted_yn = 'N'"),
            new Use("검사 기록", "quality_inspection", "true"),
            new Use("쓰고 있는 검사 기준", "inspection_standard", "active_yn = 'Y' and deleted_yn = 'N'")));
        WAITS.put("FlowMat의 CRM이 견적을 만든다", List.of(new Use("영업 기회", "opportunity", "true")));
        WAITS.put("외부 연동이 FlowMat의 품목·재고를 읽고 쓴다", List.of(new Use("연동 작업", "integration_job", "deleted_yn = 'N'")));
    }

    private MoveCheck() {
    }

    /** Why each of the chosen projects cannot be moved; empty when all can. */
    static List<String> reasonsToWait(Connection flowMat, List<String> projects) throws SQLException {
        List<String> reasons = new ArrayList<>();
        Map<String, String> known = strings(flowMat, "select project_id, deleted_yn from project where " + ErpTables.OF_CHOSEN);
        for (String project : projects) {
            if (!known.containsKey(project)) {
                reasons.add(project + ": FlowMat에 없는 프로젝트다.");
            } else if ("Y".equals(known.get(project))) {
                reasons.add(project + ": FlowMat에서 삭제한 프로젝트다.");
            }
        }
        for (Map.Entry<String, List<Use>> wait : WAITS.entrySet()) {
            Map<String, List<String>> found = new LinkedHashMap<>();
            for (Use use : wait.getValue()) {
                counts(flowMat, use).forEach((project, count) -> found.computeIfAbsent(project, one -> new ArrayList<>())
                    .add(use.what() + " " + count + "건(" + use.table() + ")"));
            }
            found.forEach((project, uses) -> reasons.add(project + ": " + wait.getKey() + " — " + String.join(", ", uses)));
        }
        return reasons;
    }

    /** What the owner should know of, though it stops nothing. */
    static List<String> staysBehind(Connection flowMat) throws SQLException {
        List<String> notes = new ArrayList<>();
        strings(flowMat, "select p.project_id, '' from project p left join project_edition e using (project_id) where "
            + ErpTables.OF_CHOSEN.replaceFirst("project_id", "p.project_id") + " and coalesce(e.mes_enabled, true) order by 1")
            .forEach((project, none) -> notes.add(project + ": 생산(MES) 기능이 켜져 있다. 전환하기 전에 FlowMat의 프로젝트 설정에서 끈다"));
        for (Use use : STAYS) {
            counts(flowMat, use).forEach((project, count) -> notes.add(project + ": " + use.what() + " (" + count + "건)"));
        }
        return notes;
    }

    private static Map<String, String> counts(Connection flowMat, Use use) throws SQLException {
        return strings(flowMat, "select project_id, count(*) from " + use.table() + " where " + ErpTables.OF_CHOSEN + " and (" + use.where()
            + ") group by project_id order by project_id");
    }

    private static Map<String, String> strings(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            Map<String, String> found = new LinkedHashMap<>();
            while (rows.next()) {
                found.put(rows.getString(1), rows.getString(2));
            }
            return found;
        }
    }
}
