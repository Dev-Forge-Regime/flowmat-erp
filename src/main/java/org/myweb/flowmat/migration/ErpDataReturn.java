package org.myweb.flowmat.migration;

import java.io.PrintStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.myweb.flowmat.migration.ErpDataCopy.Refused;

/**
 * Brings the chosen projects' ERP records back into FlowMat as they are here (docs/adr/ADR-002). Rows are added, changed and
 * deleted by their ids and never replaced, because FlowMat's other modules point to them. Refused unless FlowMat's side is as the
 * copy left it; one transaction there, kept only when the check of the copy finds both sides the same.
 */
final class ErpDataReturn {
    /** Later than this after the copy, going back is no longer offered (ADR-002 decision 7). */
    static final int DAYS = 14;
    private static final String UNIQUE_VIOLATION = "23505";

    /** The units are every company's, so they are only added. */
    private static final List<ErpTables.Table> OWN = ErpTables.ALL.stream().filter(one -> !one.name().equals(ErpTables.UNITS)).toList();

    private final Connection flowMat;
    private final Connection here;
    private final List<String> projects;
    private final Map<String, List<String>> columns;
    private final PrintStream out;

    private static final class Change {
        private int added;
        private int changed;
        private int deleted;
    }

    ErpDataReturn(Connection flowMat, Connection here, List<String> projects, Map<String, List<String>> columns, PrintStream out) {
        this.flowMat = flowMat;
        this.here = here;
        this.projects = projects;
        this.columns = columns;
        this.out = out;
    }

    /** Before the copy is kept: what each project's tables hold, the same on both sides at that moment. */
    static void writeDownWhatWasLeft(Connection flowMat, Connection here, List<String> projects, Map<String, List<String>> columns)
        throws SQLException {
        String version = ErpDataCopy.version(flowMat);
        try (PreparedStatement insert = here.prepareStatement("insert into " + ErpTables.LEFT
            + " (project_id, table_name, row_count, content_sum, flowmat_version, copied_at) values (?, ?, ?, ?, ?, now())")) {
            for (String project : projects) {
                ErpDataCopy.choose(here, List.of(project));
                for (ErpTables.Table table : watched()) {
                    Comparison.Content content = Comparison.content(here, table, columns.get(table.name()));
                    insert.setString(1, project);
                    insert.setString(2, table.name());
                    insert.setLong(3, content.rows());
                    insert.setBigDecimal(4, content.sum());
                    insert.setString(5, version);
                    insert.addBatch();
                }
            }
            insert.executeBatch();
        }
        ErpDataCopy.choose(here, projects);
    }

    /** A later migration may have given old rows a new meaning, even where the columns are still the same. */
    static void requireTheSameFlowMat(Connection flowMat, Connection here) throws SQLException {
        if (!ErpDataCopy.exists(here, ErpTables.LEFT)) {
            throw new Refused("대상에 " + ErpTables.LEFT + " 표가 없다. 옮길 때의 기록이 없어 돌려놓을 수 없다.");
        }
        String now = ErpDataCopy.version(flowMat);
        try (Statement statement = here.createStatement(); ResultSet rows = statement.executeQuery("select distinct flowmat_version from "
            + ErpTables.LEFT + " where " + ErpTables.OF_CHOSEN)) {
            while (rows.next()) {
                if (!rows.getString(1).equals(now)) {
                    throw new Refused("옮긴 뒤에 FlowMat의 DB가 바뀌었다: 옮길 때 " + rows.getString(1) + ", 지금 " + now
                        + ". 돌려놓지 않는다. FlowMat은 그대로다.");
                }
            }
        }
    }

    private static List<ErpTables.Table> watched() {
        return OWN.stream().filter(one -> !one.name().equals(ErpTables.ALERTS)).toList();
    }

    /** @param keep false undoes everything at the end, after the same checks */
    Comparison.Result run(boolean keep) throws SQLException {
        long started = System.nanoTime();
        // Nothing is written here after this, so what is brought back is all there is.
        List<String> tables = ErpTables.ALL.stream().map(ErpTables.Table::name).toList();
        ErpDataCopy.lock(here, tables);
        requireInTime();
        requireAsTheCopyLeftIt();
        for (ErpTables.Table table : ErpTables.ALL) {
            List<String> names = columns.get(table.name());
            try (Statement statement = flowMat.createStatement()) {
                statement.execute("create temporary table " + staged(table) + " (like public." + table.name() + ") on commit drop");
                ErpDataCopy.copy(here, "select " + String.join(", ", names) + " from " + table.name() + " where " + table.scope(), flowMat,
                    staged(table), names);
                statement.execute("analyze " + staged(table));
            }
        }
        // Other companies wait from here on, so what takes long and can be done before is done. What was checked is checked again.
        long locked = System.nanoTime();
        ErpDataCopy.lock(flowMat, tables);
        requireTheSameFlowMat(flowMat, here);
        requireAsTheCopyLeftIt();
        requireOnlyGrown();
        int units = addUnits();
        Map<String, Change> changes = apply();
        Comparison.Result result = Comparison.compare(flowMat, here, OWN, columns);
        Comparison.print(result, out);
        if (!result.same()) {
            flowMat.rollback();
            throw new Refused("돌려놓은 기록이 여기와 달라 되돌렸다. FlowMat은 그대로다.");
        }
        print(changes, units, keep);
        if (keep) {
            flowMat.commit();
        } else {
            flowMat.rollback();
        }
        double waited = (System.nanoTime() - locked) / 1e9;
        here.rollback();
        out.printf("%s: 프로젝트 %d개, %,d건 대조, %.1f초. 그 가운데 %.1f초 동안 FlowMat의 다른 회사도 ERP 기록을 쓰지 못했다.%n",
            keep ? "FlowMat에 돌려놓음" : "시험만 함. FlowMat은 그대로다", projects.size(), result.rows(), (System.nanoTime() - started) / 1e9, waited);
        return result;
    }

    private void requireInTime() throws SQLException {
        Map<String, Boolean> inTime = new LinkedHashMap<>();
        try (Statement statement = here.createStatement(); ResultSet rows = statement.executeQuery("select project_id, "
            + "min(copied_at) > now() - interval '" + DAYS + " days' from " + ErpTables.LEFT + " where " + ErpTables.OF_CHOSEN + " group by 1")) {
            while (rows.next()) {
                inTime.put(rows.getString(1), rows.getBoolean(2));
            }
        }
        for (String project : projects) {
            if (!inTime.containsKey(project)) {
                throw new Refused(project + ": 이 DB로 옮겨 온 프로젝트가 아니다. 옮길 때의 기록이 없어 돌려놓을 수 없다.");
            }
            if (!inTime.get(project)) {
                throw new Refused(project + ": 옮긴 지 " + DAYS + "일이 지났다. 이제 돌아가지 않고 여기서 고친다(ADR-002).");
            }
        }
    }

    private void requireAsTheCopyLeftIt() throws SQLException {
        ErpDataCopy.requireNothingToWaitFor(flowMat, projects, "옮긴 뒤에 FlowMat에서 새로 쓰기 시작한 것이 있어 돌려놓지 않는다. FlowMat은 그대로다.");
        List<String> touched = new ArrayList<>();
        try (PreparedStatement left = here.prepareStatement("select row_count, content_sum from " + ErpTables.LEFT
            + " where project_id = ? and table_name = ?")) {
            for (String project : projects) {
                ErpDataCopy.choose(flowMat, List.of(project));
                for (ErpTables.Table table : watched()) {
                    left.setString(1, project);
                    left.setString(2, table.name());
                    Comparison.Content now = Comparison.content(flowMat, table, columns.get(table.name()));
                    try (ResultSet row = left.executeQuery()) {
                        if (!row.next()) {
                            touched.add(project + ": " + table.name() + " — 옮길 때의 기록이 없다");
                        } else if (row.getLong(1) != now.rows() || row.getBigDecimal(2).compareTo(now.sum()) != 0) {
                            touched.add(project + ": " + table.name() + " — 옮길 때 " + row.getLong(1) + "건, 지금 " + now.rows() + "건"
                                + (row.getLong(1) == now.rows() ? "이지만 내용이 다르다" : ""));
                        }
                    }
                }
            }
        }
        ErpDataCopy.choose(flowMat, projects);
        if (!touched.isEmpty()) {
            throw new Refused("옮긴 뒤에 FlowMat에서도 ERP 기록이 바뀌었다. 덮어쓰면 그것을 잃으므로 돌려놓지 않는다. FlowMat은 그대로다.\n  "
                + String.join("\n  ", touched));
        }
    }

    /** Nobody changes or takes away a row of the ledger. If it happened here, something is wrong, and it must not spread to FlowMat. */
    private void requireOnlyGrown() throws SQLException {
        List<String> wrong = new ArrayList<>();
        for (ErpTables.Table table : OWN) {
            if (ErpTables.ONLY_GROW.contains(table.name())) {
                int missing = count("select count(*) from " + table.name() + " t where t." + table.scope() + " and not exists (select 1 from "
                    + staged(table) + " b where " + sameId(table) + ")");
                int changed = count("select count(*) from " + table.name() + " t, " + staged(table) + " b where " + different(table));
                if (missing + changed > 0) {
                    wrong.add(table.name() + " — 없어진 줄 " + missing + "건, 바뀐 줄 " + changed + "건");
                }
            }
        }
        if (!wrong.isEmpty()) {
            throw new Refused("더하기만 하는 기록이 여기서 바뀌거나 없어졌다. 정상으로는 생기지 않는 일이라 덮어쓰지 않는다. FlowMat은 그대로다.\n  "
                + String.join("\n  ", wrong));
        }
    }

    private String different(ErpTables.Table table) throws SQLException {
        List<String> names = columns.get(table.name());
        return "t." + table.scope() + " and " + sameId(table) + " and " + row("t", names) + "::text is distinct from " + row("b", names) + "::text";
    }

    private int addUnits() throws SQLException {
        String names = String.join(", ", columns.get(ErpTables.UNITS));
        String staged = "erp_back_" + ErpTables.UNITS;
        try (Statement statement = flowMat.createStatement()) {
            // A name may differ; what a quantity means may not.
            String what = "(unit_id, unit_code, unit_type, base_unit_code, conversion_rate)";
            List<String> different = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery("select b.unit_code from " + staged + " b join " + ErpTables.UNITS
                + " u on u.unit_id = b.unit_id or lower(u.unit_code) = lower(b.unit_code) where " + what.replaceAll("(\\w+)", "u.$1")
                + " is distinct from " + what.replaceAll("(\\w+)", "b.$1") + " order by 1")) {
                while (rows.next()) {
                    different.add(rows.getString(1));
                }
            }
            if (!different.isEmpty()) {
                throw new Refused("단위가 두 쪽에서 다르다: " + String.join(", ", different)
                    + ". 모든 회사가 함께 쓰는 표라 바꾸지 않는다. FlowMat은 그대로다.");
            }
            return statement.executeUpdate("insert into " + ErpTables.UNITS + " (" + names + ") select " + names + " from " + staged
                + " b where not exists (select 1 from " + ErpTables.UNITS + " u where u.unit_id = b.unit_id)");
        }
    }

    /** Deletes first, children before their parents, so that what they held is free; then parents before their children. */
    private Map<String, Change> apply() throws SQLException {
        Map<String, Change> changes = new LinkedHashMap<>();
        OWN.forEach(table -> changes.put(table.name(), new Change()));
        for (ErpTables.Table table : OWN.reversed()) {
            changes.get(table.name()).deleted = execute(table, "delete from " + table.name() + " t where t." + table.scope()
                + " and not exists (select 1 from " + staged(table) + " b where " + sameId(table) + ")");
        }
        for (ErpTables.Table table : OWN) {
            Change change = changes.get(table.name());
            change.changed = update(table);
            String names = String.join(", ", columns.get(table.name()));
            change.added = execute(table, "insert into " + table.name() + " (" + names + ") select " + names + " from " + staged(table)
                + " b where not exists (select 1 from " + table.name() + " t where " + sameId(table) + ")");
        }
        return changes;
    }

    /**
     * All rows that differ at once; or, when one takes a name or number another one still has, one after the other until no more can
     * be changed. Two that swapped theirs cannot, and then the comparison would fail: that is refused here, by name.
     */
    private int update(ErpTables.Table table) throws SQLException {
        List<String> names = columns.get(table.name());
        String different = different(table);
        String update = "update " + table.name() + " t set (" + String.join(", ", names) + ") = " + row("b", names) + " from " + staged(table)
            + " b where " + different;
        Savepoint before = flowMat.setSavepoint();
        try (Statement statement = flowMat.createStatement()) {
            return statement.executeUpdate(update);
        } catch (SQLException e) {
            if (!UNIQUE_VIOLATION.equals(e.getSQLState())) {
                throw stopped(table, e);
            }
            flowMat.rollback(before);
        }
        String count = "select count(*) from " + table.name() + " t, " + staged(table) + " b where " + different;
        int all = count(count);
        execute(table, """
            do $$
            declare
                one record;
                done int;
            begin
                loop
                    done := 0;
                    for one in select b.ctid as at from %s t, %s b where %s loop
                        begin
                            %s and b.ctid = one.at;
                            done := done + 1;
                        exception when unique_violation then null;
                        end;
                    end loop;
                    exit when done = 0;
                end loop;
            end $$""".formatted(table.name(), staged(table), different, update));
        int left = count(count);
        if (left > 0) {
            throw new Refused(table.name() + ": " + left + "건이 서로의 이름이나 번호를 맞바꾸어 차례로 고칠 수 없다. 여기서 하나의 이름을 "
                + "바꾼 뒤 다시 한다. FlowMat은 그대로다.");
        }
        return all;
    }

    private int execute(ErpTables.Table table, String sql) throws SQLException {
        try (Statement statement = flowMat.createStatement()) {
            return statement.executeUpdate(sql);
        } catch (SQLException e) {
            throw stopped(table, e);
        }
    }

    private static SQLException stopped(ErpTables.Table table, SQLException e) {
        return new SQLException(table.name() + " 표를 돌려놓다 멈췄다. FlowMat은 그대로다. " + e.getMessage(), e.getSQLState(), e);
    }

    private int count(String sql) throws SQLException {
        try (Statement statement = flowMat.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getInt(1);
        }
    }

    private String sameId(ErpTables.Table table) throws SQLException {
        List<String> keys = new ArrayList<>();
        try (Statement statement = flowMat.createStatement(); ResultSet rows = statement.executeQuery("select quote_ident(a.attname) from pg_index i "
            + "join pg_attribute a on a.attrelid = i.indrelid and a.attnum = any(i.indkey) where i.indisprimary and i.indrelid = 'public."
            + table.name() + "'::regclass")) {
            while (rows.next()) {
                keys.add(rows.getString(1));
            }
        }
        return keys.stream().map(key -> "t." + key + " = b." + key).collect(Collectors.joining(" and "));
    }

    private static String row(String alias, List<String> names) {
        return names.stream().map(name -> alias + "." + name).collect(Collectors.joining(", ", "row(", ")"));
    }

    private static String staged(ErpTables.Table table) {
        return "erp_back_" + table.name();
    }

    private void print(Map<String, Change> changes, int units, boolean keep) {
        out.println("\n[FlowMat에서 " + (keep ? "바뀐" : "바뀔") + " 것]");
        if (units > 0) {
            out.printf("  %-34s 더함 %,d%n", ErpTables.UNITS, units);
        }
        changes.forEach((table, one) -> {
            if (one.added + one.changed + one.deleted > 0) {
                out.printf("  %-34s 더함 %,d, 고침 %,d, 지움 %,d%n", table, one.added, one.changed, one.deleted);
            }
        });
        out.println("  나머지 표는 그대로다.");
    }
}
