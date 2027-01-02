package org.myweb.flowmat.migration;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyIn;
import org.postgresql.copy.CopyManager;
import org.postgresql.copy.CopyOut;

/**
 * Copies the ERP records of chosen projects from FlowMat's database into an empty one of this service, and compares the two
 * (docs/data-copy.md). FlowMat's side is only read, as it was at one moment. The target is written in one transaction, which is
 * kept only when both sides then agree, so a run that stops leaves it empty.
 *
 * <p>Modes: {@code copy} copies and compares; {@code verify} only compares; {@code return} brings back into FlowMat what was written
 * here since ({@link ErpDataReturn}), and {@code try-return} does the same and undoes it. In all of them the source is FlowMat and
 * the target this service. All but {@code verify} need the projects to be marked as moved in FlowMat, and hold their locks there
 * ({@link MovedMark}). Exit status: 0 when the two agree and nothing needs
 * a look first, 1 when not, 2 for a run that was refused or failed.
 */
public final class ErpDataCopy {
    public enum Mode { COPY, VERIFY, TRY_RETURN, RETURN }

    /** Passwords come from the environment, never from the command line. */
    public record Options(Mode mode, List<String> projects, String sourceUrl, String sourceUser, String sourcePassword, String targetUrl,
                          String targetUser, String targetPassword) {
    }

    /** A run that must not go ahead; nothing was written. */
    public static class Refused extends RuntimeException {
        public Refused(String message) {
            super(message);
        }
    }

    private static final String WAITS = "아직 옮길 수 없다(ADR-001). 아무것도 쓰지 않았다.";
    private static final List<String> MODES = List.of("copy", "verify", "try-return", "return");

    private ErpDataCopy() {
    }

    public static void main(String[] args) {
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        int status;
        try {
            status = run(parse(args, System.getenv()), out).agrees() ? 0 : 1;
        } catch (Refused e) {
            out.println("거절: " + e.getMessage());
            status = 2;
        } catch (SQLException e) {
            out.println("실패: " + e.getMessage());
            status = 2;
        }
        System.exit(status);
    }

    static Options parse(String[] args, Map<String, String> env) {
        Map<String, String> named = new LinkedHashMap<>();
        Mode mode = null;
        for (String arg : args) {
            if (arg.startsWith("--") && arg.contains("=")) {
                named.put(arg.substring(2, arg.indexOf('=')), arg.substring(arg.indexOf('=') + 1));
            } else if (mode == null && MODES.contains(arg)) {
                mode = Mode.valueOf(arg.toUpperCase(Locale.ROOT).replace('-', '_'));
            } else if (!arg.isBlank()) {
                throw new Refused("알 수 없는 인자: " + arg);
            }
        }
        if (mode == null) {
            throw new Refused("copy, verify, try-return, return 가운데 하나를 적는다");
        }
        List<String> projects = Arrays.stream(required(named, "projects").split(",")).map(String::trim).filter(one -> !one.isEmpty())
            .distinct().toList();
        if (projects.isEmpty()) {
            throw new Refused("--projects= 에 프로젝트 id를 적는다");
        }
        Options options = new Options(mode, projects, required(named, "source-url"), required(named, "source-user"),
            env.getOrDefault("ERP_COPY_SOURCE_PASSWORD", ""), required(named, "target-url"), required(named, "target-user"),
            env.getOrDefault("ERP_COPY_TARGET_PASSWORD", ""));
        if (!named.isEmpty()) {
            throw new Refused("알 수 없는 인자: " + named.keySet());
        }
        return options;
    }

    private static String required(Map<String, String> named, String name) {
        String value = named.remove(name);
        if (value == null || value.isBlank()) {
            throw new Refused("--" + name + "= 이 필요하다");
        }
        return value;
    }

    static Comparison.Result run(Options options, PrintStream out) throws SQLException {
        try (Connection flowMat = DriverManager.getConnection(options.sourceUrl(), options.sourceUser(), options.sourcePassword());
             Connection mark = DriverManager.getConnection(options.sourceUrl(), options.sourceUser(), options.sourcePassword());
             Connection here = DriverManager.getConnection(options.targetUrl(), options.targetUser(), options.targetPassword())) {
            boolean back = options.mode() == Mode.TRY_RETURN || options.mode() == Mode.RETURN;
            prepare(flowMat, options.projects(), !back);
            prepare(here, options.projects(), options.mode() == Mode.VERIFY);
            requireTheRightDatabases(flowMat, here);
            if (options.mode() == Mode.COPY) {
                requireNothingToWaitFor(flowMat, options.projects(), WAITS);
                // On a connection of its own: the reading one sees FlowMat as it was at its first question, which has to come after this.
                flowMat.rollback();
                mark.setAutoCommit(false);
                mark.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
                MovedMark.hold(mark, options.projects());
            }
            if (back) {
                MovedMark.hold(flowMat, options.projects());
                ErpDataReturn.requireTheSameFlowMat(flowMat, here);
            }
            Map<String, List<String>> columns = sameColumns(flowMat, here);
            Comparison.Result result = back ? new ErpDataReturn(flowMat, here, options.projects(), columns, out).run(options.mode() == Mode.RETURN)
                : options.mode() == Mode.COPY ? copy(flowMat, mark, here, options.projects(), columns, out)
                : Comparison.compare(flowMat, here, ErpTables.ALL, columns);
            if (options.mode() == Mode.VERIFY) {
                Comparison.print(result, out);
            }
            List<String> notes = back ? List.of() : MoveCheck.staysBehind(flowMat);
            if (!notes.isEmpty()) {
                out.println("\n[옮기지 않는 것 가운데 알아 둘 것]\n  " + String.join("\n  ", notes));
            }
            return result;
        }
    }

    private static Comparison.Result copy(Connection source, Connection mark, Connection target, List<String> projects,
                                          Map<String, List<String>> columns, PrintStream out) throws SQLException {
        long started = System.nanoTime();
        requireNothingToWaitFor(source, projects, WAITS);
        lockEmpty(target);
        for (ErpTables.Table table : ErpTables.ALL) {
            copy(source, "select " + String.join(", ", columns.get(table.name())) + " from " + table.name() + " where " + table.scope(),
                target, table.name(), columns.get(table.name()));
        }
        analyze(target);
        Comparison.Result result = Comparison.compare(source, target, ErpTables.ALL, columns);
        Comparison.print(result, out);
        if (!result.same()) {
            target.rollback();
            throw new Refused("옮긴 기록이 FlowMat과 달라 되돌렸다. 대상은 비어 있다.");
        }
        ErpDataReturn.writeDownWhatWasLeft(source, target, projects, columns);
        // The lock is gone if its connection is; then this fails, and nothing is kept.
        MovedMark.requireMarked(mark, projects);
        target.commit();
        out.printf("옮김: 프로젝트 %d개, %,d건, %.1f초%n", projects.size(), result.rows(), (System.nanoTime() - started) / 1e9);
        return result;
    }

    static void requireNothingToWaitFor(Connection flowMat, List<String> projects, String refusal) throws SQLException {
        List<String> reasons = MoveCheck.reasonsToWait(flowMat, projects);
        if (!reasons.isEmpty()) {
            throw new Refused(refusal + "\n  " + String.join("\n  ", reasons));
        }
    }

    /** Which projects a connection's statements are about. */
    static void choose(Connection connection, List<String> projects) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("select set_config(?, ?, false)")) {
            statement.setString(1, ErpTables.CHOSEN);
            statement.setString(2, String.join(",", projects));
            statement.execute();
        }
    }

    private static void prepare(Connection connection, List<String> projects, boolean readOnly) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            // Times are compared as text, so both sides write them in the same zone.
            statement.execute("set time zone 'UTC'");
            if (readOnly) {
                statement.execute("set session characteristics as transaction read only");
            }
        }
        for (String project : projects) {
            if (project.contains(",")) {
                throw new Refused("프로젝트 id에 쉼표가 있다: " + project);
            }
        }
        choose(connection, projects);
        connection.setReadOnly(readOnly);
        if (readOnly) {
            // Every table as it was at one moment: documents and the stock they moved belong together, and FlowMat may be in use.
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        }
        connection.setAutoCommit(false);
    }

    private static void requireTheRightDatabases(Connection source, Connection target) throws SQLException {
        if (!exists(source, "project") || !exists(source, "work_order") || !exists(source, "flyway_schema_history")) {
            throw new Refused("원본이 FlowMat의 DB가 아니다(project, work_order, flyway_schema_history 가운데 없는 표가 있다).");
        }
        if (exists(target, "project") || exists(target, "work_order")) {
            throw new Refused("대상이 FlowMat의 DB로 보인다(project, work_order 표가 있다). 대상은 이 서비스의 DB여야 한다.");
        }
    }

    /** The last migration FlowMat's database has had, and how many: one that was put in late changes only the second. */
    static String version(Connection flowMat) throws SQLException {
        try (Statement statement = flowMat.createStatement(); ResultSet rows = statement.executeQuery("select (select version from "
            + "flyway_schema_history where success and version is not null order by installed_rank desc limit 1), count(*) "
            + "from flyway_schema_history where success")) {
            rows.next();
            return "V" + rows.getString(1) + "(" + rows.getLong(2) + "개)";
        }
    }

    static boolean exists(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("select to_regclass('public." + table + "') is not null")) {
            rows.next();
            return rows.getBoolean(1);
        }
    }

    /** Each table's columns. A column only one side has would be lost without a word, so that is refused. */
    private static Map<String, List<String>> sameColumns(Connection source, Connection target) throws SQLException {
        Map<String, Map<String, String>> here = columns(target);
        Map<String, Map<String, String>> there = columns(source);
        List<String> problems = new ArrayList<>();
        Map<String, List<String>> names = new LinkedHashMap<>();
        for (ErpTables.Table table : ErpTables.ALL) {
            Map<String, String> wanted = here.remove(table.name());
            Map<String, String> given = there.get(table.name());
            if (wanted == null || given == null) {
                problems.add((wanted == null ? "대상" : "원본") + "에 " + table.name() + " 표가 없다");
            } else if (!wanted.equals(given)) {
                problems.add(table.name() + " 표의 칼럼이 다르다: FlowMat " + given + ", 새 서비스 " + wanted);
            } else {
                names.put(table.name(), List.copyOf(wanted.keySet()));
            }
        }
        here.keySet().removeAll(ErpTables.NOT_COPIED);
        here.remove("flyway_schema_history");
        if (!here.isEmpty()) {
            problems.add("이 도구가 모르는 표가 대상에 있다: " + here.keySet());
        }
        if (!problems.isEmpty()) {
            throw new Refused("두 DB의 표가 맞지 않는다. FlowMat과 이 서비스의 판이 맞는지 본다.\n  " + String.join("\n  ", problems));
        }
        return names;
    }

    private static Map<String, Map<String, String>> columns(Connection connection) throws SQLException {
        Map<String, Map<String, String>> found = new TreeMap<>();
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery("""
            select c.relname, quote_ident(a.attname), format_type(a.atttypid, a.atttypmod)
            from pg_class c join pg_attribute a on a.attrelid = c.oid and a.attnum > 0 and not a.attisdropped
            where c.relnamespace = 'public'::regnamespace and c.relkind in ('r', 'p')""")) {
            while (rows.next()) {
                found.computeIfAbsent(rows.getString(1), one -> new TreeMap<>()).put(rows.getString(2), rows.getString(3));
            }
        }
        return found;
    }

    /** Keeps everyone else from writing the service's tables until this is done; they can read. */
    private static List<String> lock(Connection here) throws SQLException {
        List<String> tables = new ArrayList<>(ErpTables.ALL.stream().map(ErpTables.Table::name).toList());
        tables.addAll(ErpTables.NOT_COPIED);
        lock(here, tables);
        return tables;
    }

    static void lock(Connection connection, List<String> tables) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("set local lock_timeout = '10s'");
            statement.execute("lock table " + String.join(", ", tables) + " in exclusive mode");
        }
    }

    /** Takes only a target without any record. */
    private static void lockEmpty(Connection target) throws SQLException {
        List<String> tables = lock(target);
        List<String> filled = new ArrayList<>();
        try (Statement statement = target.createStatement()) {
            for (String table : tables) {
                try (ResultSet rows = statement.executeQuery("select exists(select 1 from " + table + ")")) {
                    rows.next();
                    if (rows.getBoolean(1) && !table.equals(ErpTables.UNITS)) {
                        filled.add(table);
                    }
                }
            }
            if (!filled.isEmpty()) {
                throw new Refused("대상에 이미 기록이 있다: " + String.join(", ", filled)
                    + ". 빈 DB에만 옮긴다. 아무것도 쓰지 않았다(docs/data-copy.md, '다시 하기').");
            }
            // The units of V2: FlowMat's take their place, with the same ids and whatever was changed or added there.
            statement.execute("delete from " + ErpTables.UNITS);
        }
    }

    /** As PostgreSQL writes and reads them itself, so no value passes through a Java type. */
    static void copy(Connection from, String select, Connection to, String table, List<String> columns) throws SQLException {
        CopyOut read = manager(from).copyOut("copy (" + select + ") to stdout");
        try {
            CopyIn write = manager(to).copyIn("copy " + table + " (" + String.join(", ", columns) + ") from stdin");
            for (byte[] row = read.readFromCopy(); row != null; row = read.readFromCopy()) {
                write.writeToCopy(row, 0, row.length);
            }
            write.endCopy();
        } catch (SQLException e) {
            throw new SQLException(table + " 표를 옮기다 멈췄다. 아무것도 남기지 않았다. " + e.getMessage(), e);
        }
    }

    private static CopyManager manager(Connection connection) throws SQLException {
        return connection.unwrap(PGConnection.class).getCopyAPI();
    }

    /** The planner knows nothing yet of what was just written, and the comparison would take minutes instead of seconds. */
    private static void analyze(Connection target) throws SQLException {
        try (Statement statement = target.createStatement()) {
            statement.execute("analyze " + String.join(", ", ErpTables.ALL.stream().map(ErpTables.Table::name).toList()));
        }
    }
}
