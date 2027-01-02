package org.myweb.flowmat.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.myweb.flowmat.migration.Comparison.FigureCheck;
import org.myweb.flowmat.migration.Comparison.Result;
import org.myweb.flowmat.migration.ErpDataCopy.Mode;
import org.myweb.flowmat.migration.ErpDataCopy.Options;
import org.testcontainers.containers.PostgreSQLContainer;

/** FlowMat's tables with a made-up company in them, and an empty database of this service, for the rehearsals of docs/data-copy.md. */
abstract class Rehearsal {
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");
    static final String COMPANY = "prj-company";
    static final String OTHER = "prj-other";
    static final String FACTORY = "prj-factory";
    /** May read FlowMat's tables and nothing else. */
    static final String READER = "flowmat_reader";

    static MadeUpCompany company;
    static JsonNode receivables;
    static JsonNode payables;
    static int databases;

    @BeforeAll
    static void fillFlowMat() throws Exception {
        POSTGRES.start();
        run("postgres", "create database flowmat", "create database erp_empty", "create role " + READER + " login password 'reader'");
        run("flowmat", resource("flowmat-source/V200.sql"), Files.readString(Path.of("src/main/resources/db/migration/V2__units.sql")),
            // What the check of the version reads of Flyway's own table.
            "create table flyway_schema_history (installed_rank int primary key, version varchar(50), success boolean not null)",
            "insert into flyway_schema_history values (197, '199', true), (198, '200', true)",
            "insert into unit_master (unit_id, unit_code, unit_name, unit_type) values ('unit_roll', 'roll', '롤', 'count')");
        for (String project : List.of("prj_demo_main", COMPANY, OTHER, FACTORY)) {
            run("flowmat", "insert into project (project_id, project_name, owner_id) values ('" + project + "', '" + project + "', 'demo-owner')");
        }
        // The made-up FlowMat that says who is signed in, as in the other tests; FlowMat's own tables do not have it.
        run("flowmat", resource("db/flowmat/V9000__made_up_flowmat.sql"));
        signUp("flowmat");
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        try (RunningService onFlowMat = new RunningService(url("flowmat"), POSTGRES.getUsername(), POSTGRES.getPassword(), false)) {
            guard("flowmat");
            company = new MadeUpCompany(onFlowMat, COMPANY, today).write();
            new MadeUpCompany(onFlowMat, OTHER, today).small();
            receivables = onFlowMat.get("/receivables?projectId=" + COMPANY);
            payables = onFlowMat.get("/payables?projectId=" + COMPANY);
        }
        unguard("flowmat");
        run("flowmat", resource("flowmat-source/rest.sql"),
            "insert into work_order (work_order_id, project_id, work_order_number, work_order_title) values ('wo-1', '" + FACTORY + "', 'W-1', 'Mix')",
            "grant select on all tables in schema public to " + READER);
        // As on the day: marked as moved first, then copied.
        run("flowmat", "insert into project_product_move (project_id, product, moved_at, moved_by) select project_id, 'erp', now(), 'operator' from project");
        Flyway.configure().dataSource(url("erp_empty"), POSTGRES.getUsername(), POSTGRES.getPassword()).locations("classpath:db/migration")
            .load().migrate();
    }

    @AfterAll
    static void stop() {
        POSTGRES.stop();
    }

    record Output(Result result, String text) {
    }

    static Output copy(String source, String target, String... projects) throws SQLException {
        return ask(Mode.COPY, source, target, projects);
    }

    static Output verify(String source, String target, String... projects) throws SQLException {
        return ask(Mode.VERIFY, source, target, projects);
    }

    static Output ask(Mode mode, String source, String target, String... projects) throws SQLException {
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        Result result = ErpDataCopy.run(options(mode, source, target, projects), new PrintStream(text, true, StandardCharsets.UTF_8));
        return new Output(result, text.toString(StandardCharsets.UTF_8));
    }

    static Options options(Mode mode, String source, String target, String... projects) {
        boolean back = mode == Mode.TRY_RETURN || mode == Mode.RETURN;
        return new Options(mode, List.of(projects), url(source), back ? POSTGRES.getUsername() : READER, back ? POSTGRES.getPassword() : "reader", url(target), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    static PrintStream quiet() {
        return new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
    }

    static FigureCheck figure(Result result, String title) {
        return result.figures().stream().filter(one -> one.title().equals(title)).findFirst().orElseThrow();
    }

    static void assertNext(Map<String, String> numbers, String document, JsonNode given) {
        assertThat(numbers.get(COMPANY + " · " + document)).as(document).endsWith("다음 " + given.asText());
    }

    /** Each partner of the service's list is in the check with the same amounts. */
    static void assertFigures(FigureCheck check, JsonNode list, String paid) {
        assertThat(list).isNotEmpty();
        for (JsonNode one : list) {
            assertThat(check.target().entrySet().stream().filter(entry -> entry.getKey().contains(one.path("partnerId").asText()))
                .map(Map.Entry::getValue)).containsExactly("청구 " + plain(one, "invoiced") + ", " + (paid.equals("paid") ? "지급 " : "받음 ")
                + plain(one, paid) + ", 잔액 " + plain(one, "balance") + ", 아직 배분 안 함 " + plain(one, "unapplied"));
        }
    }

    static String plain(JsonNode row, String field) {
        BigDecimal value = row.path(field).decimalValue();
        return value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString();
    }

    static BigDecimal balance(RunningService erp, String list, String partner) {
        return amount(erp.get(list + "?projectId=" + COMPANY), partner, "balance");
    }

    static BigDecimal amount(JsonNode list, String partner, String field) {
        for (JsonNode one : list) {
            if (one.path("partnerId").asText().equals(partner)) {
                return one.path(field).decimalValue();
            }
        }
        throw new IllegalStateException(partner + " in " + list);
    }

    static String stock(String database, String inventory) throws SQLException {
        return query(database, "select trim_scale(quantity) from inventory where inventory_id = '" + inventory + "'").get(0);
    }

    /** The made-up FlowMat's projects, whose ids are the copied ones. */
    static void signUp(String database) throws SQLException {
        for (String project : List.of(COMPANY, OTHER)) {
            run(database, "insert into flowmat.project (project_id, project_name, owner_id) values ('" + project + "', '" + project + "', 'demo-owner')");
        }
    }

    /** From here on a change to a table of {@code ErpTables.ONLY_GROW} fails: the service itself shows that the list is right. */
    static void guard(String database) throws SQLException {
        run(database, "create function only_grows() returns trigger language plpgsql as $$ begin raise exception '% only grows', tg_table_name; "
            + "end $$");
        for (String table : ErpTables.ONLY_GROW) {
            run(database, "create trigger only_grows before update or delete on " + table + " for each row execute function only_grows()");
        }
    }

    static void unguard(String database) throws SQLException {
        run(database, "drop function only_grows() cascade");
    }

    /** A copy of a database of the container, to be written to by one test. */
    static String fresh(String template) throws SQLException {
        String name = "t" + ++databases;
        run("postgres", "create database " + name + " template " + template);
        return name;
    }

    static List<String> everyRow(String database) throws SQLException {
        List<String> tables = query(database, "select relname from pg_class where relnamespace = 'public'::regnamespace and relkind = 'r' order by 1");
        return query(database, tables.stream().map(table -> "select '" + table + " ' || count(*) || ' ' || coalesce(md5(string_agg(t::text, '|' order by "
            + "t::text)), '') from " + table + " t").collect(Collectors.joining(" union all ")));
    }

    static List<String> query(String database, String sql) throws SQLException {
        try (Connection connection = connect(database); Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            List<String> values = new ArrayList<>();
            while (rows.next()) {
                values.add(rows.getString(1));
            }
            return values;
        }
    }

    static void run(String database, String... sqls) throws SQLException {
        try (Connection connection = connect(database); Statement statement = connection.createStatement()) {
            for (String sql : sqls) {
                statement.execute(sql);
            }
        }
    }

    static void unmark(String database, String project) throws SQLException {
        run(database, "update project_product_move set returned_at = clock_timestamp(), returned_by = 'operator' where project_id = '" + project + "'");
    }

    /** What FlowMat asks before it writes an ERP record (its ADR-124 decision 3): the shared lock, tried and not waited for, then the mark. */
    static boolean flowMatMayWrite(Connection flowMat, String project) throws SQLException {
        return ask(flowMat, "select pg_try_advisory_xact_lock_shared(hashtextextended('product-move|erp|" + project + "', 0))")
            && !ask(flowMat, "select exists(select 1 from project_product_move where project_id = '" + project
                + "' and product = 'erp' and (returned_at is null or returned_at >= now()))");
    }

    static boolean ask(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery(sql)) {
            row.next();
            return row.getBoolean(1);
        }
    }

    /** Until a run of the tool waits for a lock that a test holds, which is halfway through it. */
    static void untilItWaits(String database) throws Exception {
        for (int i = 0; i < 400; i++) {
            if (!query("postgres", "select 1 from pg_stat_activity where datname = '" + database + "' and wait_event_type = 'Lock'").isEmpty()) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("nothing waited in " + database);
    }

    /** Another company's day in FlowMat goes on: it writes ERP records of several tables and commits, without waiting. */
    static void otherCompanyWrites(String flowMat) throws SQLException {
        try (Connection connection = connect(flowMat); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute("set local lock_timeout = '1s'");
            assertThat(flowMatMayWrite(connection, OTHER)).isTrue();
            assertThat(statement.executeUpdate("update inventory set quantity = quantity + 1, available_quantity = available_quantity + 1 where project_id = '"
                + OTHER + "'")).isPositive();
            assertThat(statement.executeUpdate("update sales_order set note = 'during' where project_id = '" + OTHER + "'")).isPositive();
            statement.execute("insert into partner (partner_id, project_id, partner_name, customer_yn, created_by, created_at) values ('p-during', '"
                + OTHER + "', 'During', 'Y', 'u', now())");
            connection.commit();
        }
    }

    /** Even where the mark were lifted this moment, a write of the project finds its lock taken. */
    static void theProjectIsHeld(String flowMat) throws SQLException {
        try (Connection connection = connect(flowMat)) {
            connection.setAutoCommit(false);
            assertThat(ask(connection, "select pg_try_advisory_xact_lock_shared(hashtextextended('product-move|erp|" + COMPANY + "', 0))")).isFalse();
            assertThat(flowMatMayWrite(connection, COMPANY)).isFalse();
        }
    }

    static Connection connect(String database) throws SQLException {
        return DriverManager.getConnection(url(database), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    static String url(String database) {
        return "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + database;
    }

    static String resource(String name) throws IOException {
        return Files.readString(Path.of("src/test/resources", name));
    }
}
