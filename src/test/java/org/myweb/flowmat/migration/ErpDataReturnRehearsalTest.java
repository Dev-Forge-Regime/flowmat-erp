package org.myweb.flowmat.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.myweb.flowmat.migration.ErpDataCopy.Mode;
import org.myweb.flowmat.migration.ErpDataCopy.Refused;

/** Going back to FlowMat after a switch (docs/adr/ADR-002), with made-up records in databases of a throwaway container only. */
class ErpDataReturnRehearsalTest extends Rehearsal {
    /** Copied, worked with here, tried, brought back, and worked with in FlowMat again. */
    @Test
    void whatWasWrittenHereIsInFlowMatAgainAndItGoesOnThere() throws Exception {
        String source = fresh("flowmat");
        // A record of another module that points to rows of the ERP, so that they cannot be taken out and put back.
        run(source, "insert into nonconformity (nonconformity_id, project_id, ncr_no, title, severity, raised_by, raised_at, item_id, lot_id) "
            + "select 'n-1', project_id, 'NCR-1', 't', 'minor', 'u', now(), item_id, lot_id from lot_master where lot_no = 'F-1'");
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY).result().agrees()).isTrue();

        JsonNode owedHere;
        JsonNode owingHere;
        try (RunningService erp = new RunningService(url(target), POSTGRES.getUsername(), POSTGRES.getPassword(), true)) {
            signUp(target);
            guard(target);
            work(company.at(erp), erp, target);
            unguard(target);
            owedHere = erp.get("/receivables?projectId=" + COMPANY);
            owingHere = erp.get("/payables?projectId=" + COMPANY);
        }
        assertThat(owedHere).isNotEqualTo(receivables);

        List<String> before = everyRow(source);
        List<String> others = rowsOf(source, OTHER);
        Output tried = ask(Mode.TRY_RETURN, source, target, COMPANY);
        assertThat(tried.text()).contains("[FlowMat에서 바뀔 것]", "시험만 함. FlowMat은 그대로다", "결과: 두 쪽이 같다.");
        assertThat(everyRow(source)).as("a try changes nothing").isEqualTo(before);

        Output back = ask(Mode.RETURN, source, target, COMPANY);
        assertThat(back.result().agrees()).as(back.text()).isTrue();
        assertThat(back.text()).contains("[FlowMat에서 바뀐 것]", "FlowMat에 돌려놓음");
        assertThat(changes(back)).isEqualTo(changes(tried)).contains("  unit_master                        더함 1")
            .anyMatch(line -> line.matches(" +sales_price +더함 0, 고침 0, 지움 1")).anyMatch(line -> line.matches(" +sales_shipment +더함 2, .*"))
            .anyMatch(line -> line.matches(" +item +더함 0, 고침 2, 지움 0"));
        // Nothing of FlowMat's other modules or of another company, and the same rows here and there.
        assertThat(notErp(everyRow(source))).isEqualTo(notErp(before));
        assertThat(rowsOf(source, OTHER)).isEqualTo(others);
        assertThat(rowsOf(source, COMPANY)).isEqualTo(rowsOf(target, COMPANY));
        assertThat(query(source, "select count(*) from outbox_event where aggregate_id in (select sales_order_id from sales_order "
            + "where order_number = 'SO-0004' and project_id = '" + COMPANY + "')")).as("alerts are not sent again").containsExactly("0");

        Map<String, String> numbers = figure(back.result(), "다음 문서 번호").target();
        try (RunningService flowMat = new RunningService(url(source), POSTGRES.getUsername(), POSTGRES.getPassword(), false)) {
            assertThat(flowMat.get("/receivables?projectId=" + COMPANY)).isEqualTo(owedHere);
            assertThat(flowMat.get("/payables?projectId=" + COMPANY)).isEqualTo(owingHere);
            MadeUpCompany there = company.at(flowMat);
            JsonNode order = there.order(there.cafe, there.today, 1, 1700);
            assertNext(numbers, "수주", order.path("orderNumber"));
            JsonNode shipment = there.ship(order, there.today, 1);
            assertNext(numbers, "출하", shipment.path("shipmentNumber"));
            assertNext(numbers, "매출 청구서", there.invoice(there.cafe, there.today, shipment).path("invoiceNumber"));
            assertNext(numbers, "발주", there.purchase(there.roll, 1, 1).path("orderNumber"));
            flowMat.send("POST", "/customer-payments", there.with("partnerId", there.bakery, "receivedOn", there.last.toString(), "amount", 1,
                "method", "cash"), 409);
        }
        // FlowMat is in use again, so nothing may overwrite it a second time.
        assertThatThrownBy(() -> ask(Mode.RETURN, source, target, COMPANY)).isInstanceOf(Refused.class).hasMessageContaining("sales_order");
    }

    private static void work(MadeUpCompany at, RunningService erp, String target) throws SQLException {
        String order = query(target, "select sales_order_id from sales_order_line where line_id = '" + at.openOrderLine + "'").get(0);
        JsonNode shipment = at.ship(erp.get("/sales-orders/" + order), at.today, 6);
        JsonNode invoice = at.invoice(at.bakery, at.today, shipment);
        erp.post("/customer-payments", at.with("partnerId", at.bakery, "receivedOn", at.today.toString(), "amount", 5000, "method", "cash",
            "allocations", List.of(Map.of("invoiceId", invoice.path("invoiceId").asText(), "amount", 5000))));
        at.order(at.cafe, at.today, 3, 1700);
        JsonNode mistaken = at.invoice(at.cafe, at.today, at.ship(at.order(at.cafe, at.today, 2, 1700), at.today, 2));
        erp.post("/sales-invoices/" + mistaken.path("invoiceId").asText() + "/cancel", Map.of("reason", "Wrong customer"));
        at.receive(at.openPurchase, at.openPurchaseLine, 25, null);
        // The closed month is opened, put right and closed again.
        erp.post("/period-closes/reopen", at.with("reason", "A late receipt"));
        erp.post("/customer-payments", at.with("partnerId", at.cafe, "receivedOn", at.last.toString(), "amount", 700, "method", "cash"));
        erp.post("/period-closes", at.with("throughMonth", at.closed.toString()));
        // A count that corrects the stock, a movement taken back, and a price that is gone.
        erp.post("/inventory-counts", at.with("note", "Recount", "lines",
            List.of(Map.of("inventoryId", at.flourLot, "countedQuantity", 50))));
        String wrong = at.move(at.flourLot, "issue", 2).path("inventoryTransactionId").asText();
        erp.post("/inventory-transactions/" + wrong + "/reversal", MadeUpCompany.body("reason", "Wrong item"));
        // What the service has no short way to: a price deleted, a unit added, and a code that one item leaves and another takes.
        run(target, "delete from sales_price",
            "insert into unit_master (unit_id, unit_code, unit_name, unit_type) values ('unit_box', 'box', '상자', 'count')",
            "update item set item_code = 'FLOUR-OLD' where item_id = '" + at.flour + "'",
            "update item set item_code = 'FLOUR' where item_id = '" + at.roll + "'");
    }

    @Test
    void whatWasWrittenInFlowMatSinceIsNotOverwritten() throws Exception {
        String source = fresh("flowmat");
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY, OTHER).result().agrees()).isTrue();
        run(target, "update partner set note = 'x' where project_id in ('" + COMPANY + "', '" + OTHER + "')");

        // FlowMat's own sweep of alerts is not someone's work; another company's is none of this one's business.
        run(source, "update stock_alert set resolved_yn = 'Y', resolved_at = now()", "update partner set note = 'y' where project_id = '" + OTHER + "'");
        assertThat(ask(Mode.TRY_RETURN, source, target, COMPANY).result().agrees()).isTrue();
        refused(source, target, "옮긴 뒤에 FlowMat에서도", OTHER + ": partner — 옮길 때 1건, 지금 1건이지만 내용이 다르다", OTHER);

        String added = fresh(source);
        run(added, "insert into partner (partner_id, project_id, partner_name, customer_yn, created_by, created_at) values ('p-new', '" + COMPANY
            + "', 'New', 'Y', 'u', now())");
        refused(added, target, "덮어쓰면", COMPANY + ": partner — 옮길 때 3건, 지금 4건", COMPANY);
        String made = fresh(source);
        run(made, "insert into work_order (work_order_id, project_id, work_order_number, work_order_title) values ('wo-2', '" + COMPANY + "', 'W', 'Mix')");
        refused(made, target, "새로 쓰기 시작한 것", "작업지시 1건", COMPANY);
    }

    @Test
    void itIsNotOfferedLateNorForAProjectThatWasNotCopied() throws Exception {
        String source = fresh("flowmat");
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY).result().agrees()).isTrue();
        refused(source, target, "옮겨 온 프로젝트가 아니다", OTHER, OTHER);
        run(target, "update flowmat_copy set copied_at = now() - interval '13 days 23 hours'");
        assertThat(ask(Mode.TRY_RETURN, source, target, COMPANY).result().agrees()).isTrue();
        run(target, "update flowmat_copy set copied_at = now() - interval '14 days'");
        refused(source, target, "14일이 지났다", COMPANY, COMPANY);
    }

    /** A row of the ledger that changed or is gone here means something is wrong; FlowMat's is not written over. */
    @Test
    void whatOnlyGrowsMayOnlyHaveGrown() throws Exception {
        String source = fresh("flowmat");
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY).result().agrees()).isTrue();
        String changed = fresh(target);
        run(changed, "update inventory_transaction set note = 'x' where inventory_transaction_id = (select min(inventory_transaction_id) "
            + "from inventory_transaction)", "delete from purchase_cost_share");
        refused(source, changed, "덮어쓰지 않는다", "inventory_transaction — 없어진 줄 0건, 바뀐 줄 1건", COMPANY);
        refused(source, changed, "덮어쓰지 않는다", "purchase_cost_share — 없어진 줄 1건, 바뀐 줄 0건", COMPANY);
        for (String table : ErpTables.ONLY_GROW) {
            String gone = fresh(target);
            run(gone, "set session_replication_role = replica; delete from " + table);
            refused(source, gone, "덮어쓰지 않는다", table + " — 없어진 줄", COMPANY);
        }
    }

    @Test
    void aFlowMatThatMovedOnIsNotWrittenTo() throws Exception {
        String source = fresh("flowmat");
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY).result().agrees()).isTrue();
        String newer = fresh(source);
        run(newer, "insert into flyway_schema_history values (199, '201', true)", "alter table sales_order add column added_later text");
        refused(newer, target, "옮길 때 V200(2개)", "지금 V201(3개)", COMPANY);
        String late = fresh(source);
        run(late, "insert into flyway_schema_history values (195, '197.1', true)");
        refused(late, target, "옮길 때 V200(2개)", "지금 V200(3개)", COMPANY);
    }

    /** Whatever stops it halfway, FlowMat is as it was. */
    @Test
    void whatFlowMatCannotTakeLeavesItAsItWas() throws Exception {
        String source = fresh("flowmat");
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY).result().agrees()).isTrue();

        String swapped = fresh(target);
        run(swapped, "update item set item_code = 'x' where item_code = 'FLOUR'", "update item set item_code = 'FLOUR' where item_code = 'BREAD'",
            "update item set item_code = 'BREAD' where item_code = 'x'");
        refused(source, swapped, "item: 2건이", "맞바꾸어", COMPANY);

        String unit = fresh(target);
        run(unit, "update unit_master set conversion_rate = 2 where unit_id = 'unit_g'");
        refused(source, unit, "단위가 두 쪽에서 다르다: g", "모든 회사가", COMPANY);

        // Gone here, but a record of another module in FlowMat points to it.
        String gone = fresh(target);
        run(source, "insert into inspection_standard (standard_id, project_id, item_id, inspection_type, active_yn) select 's-1', project_id, item_id, "
            + "'visual', 'N' from item where item_code = 'WRAP'");
        run(gone, "delete from item where item_code = 'WRAP'");
        List<String> before = everyRow(source);
        assertThatThrownBy(() -> ask(Mode.RETURN, source, gone, COMPANY)).isInstanceOf(SQLException.class)
            .hasMessageContaining("item 표를 돌려놓다 멈췄다").hasMessageContaining("inspection_standard");
        assertThat(everyRow(source)).isEqualTo(before);

        // FlowMat changing a row on its way in is found by the check.
        String changing = fresh(source);
        run(changing, "create function note() returns trigger language plpgsql as $$ begin new.note := 'changed'; return new; end $$",
            "create trigger note before update on partner for each row execute function note()");
        run(target, "update partner set phone = '1' where partner_name = 'Mill'");
        refused(changing, target, "돌려놓은 기록이 여기와 달라", "FlowMat은 그대로다", COMPANY);
    }

    /** FlowMat's ADR-124: the return holds one project, not the tables. Halfway through it, on other connections. */
    @Test
    void anotherCompanyWritesInFlowMatDuringAReturnAndTheReturningOneCannot() throws Exception {
        String source = fresh("flowmat");
        unmark(source, OTHER);
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY).result().agrees()).isTrue();
        run(target, "update item set item_desc = 'x' where item_code = 'FLOUR' and project_id = '" + COMPANY + "'");

        run(source, "create function pause() returns trigger language plpgsql as $$ begin perform pg_advisory_xact_lock(4242); return new; end $$",
            "create trigger pause before update on item for each row when (new.project_id = '" + COMPANY + "') execute function pause()");

        CompletableFuture<Output> back;
        try (Connection busy = connect(source); Statement statement = busy.createStatement()) {
            // The return stops as it changes the item, with whatever it locks taken. A row or table held here would stop it sooner.
            busy.setAutoCommit(false);
            statement.execute("select pg_advisory_xact_lock(4242)");
            back = CompletableFuture.supplyAsync(() -> {
                try {
                    return ask(Mode.RETURN, source, target, COMPANY);
                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            });
            untilItWaits(source);
            otherCompanyWrites(source);
            theProjectIsHeld(source);
            assertThat(back).isNotDone();
            busy.rollback();
        }
        Output done = back.get(60, TimeUnit.SECONDS);
        assertThat(done.result().agrees()).as(done.text()).isTrue();
        assertThat(done.text()).contains("FlowMat에서 표시를 거둔다");
        assertThat(query(source, "select item_desc from item where item_code = 'FLOUR' and project_id = '" + COMPANY + "'")).containsExactly("x");
        assertThat(query(source, "select partner_name from partner where partner_id = 'p-during'")).as("what the other wrote stays").containsExactly("During");

        // Committed, and still marked: the returning company writes again only once an operator lifts the mark.
        try (Connection flowMat = connect(source)) {
            flowMat.setAutoCommit(false);
            assertThat(flowMatMayWrite(flowMat, COMPANY)).isFalse();
            flowMat.rollback();
            unmark(source, COMPANY);
            assertThat(flowMatMayWrite(flowMat, COMPANY)).isTrue();
        }
    }

    @Test
    void aReturnNeedsTheMarkAndWaitsForAWriteThatIsGoingOn() throws Exception {
        String source = fresh("flowmat");
        String target = fresh("erp_empty");
        assertThat(copy(source, target, COMPANY).result().agrees()).isTrue();
        try (Connection writer = connect(source)) {
            writer.setAutoCommit(false);
            ask(writer, "select pg_try_advisory_xact_lock_shared(hashtextextended('product-move|erp|" + COMPANY + "', 0))");
            assertThatThrownBy(() -> ask(Mode.RETURN, source, target, COMPANY)).isInstanceOf(SQLException.class).hasMessageContaining("lock timeout");
        }
        unmark(source, COMPANY);
        refused(source, target, "표시되지 않은 프로젝트", COMPANY, COMPANY);
        assertThatThrownBy(() -> ask(Mode.TRY_RETURN, source, target, COMPANY)).isInstanceOf(Refused.class).hasMessageContaining("표시되지 않은");
        assertThat(verify(source, target, COMPANY).result().agrees()).as("a comparison needs no mark").isTrue();
    }

    private static void refused(String source, String target, String why, String what, String project) throws SQLException {
        List<String> before = everyRow(source);
        assertThatThrownBy(() -> ask(Mode.RETURN, source, target, project)).isInstanceOf(Refused.class).hasMessageContainingAll(why, what);
        assertThat(everyRow(source)).isEqualTo(before);
    }

    private static List<String> changes(Output output) {
        return output.text().lines().filter(line -> line.contains("더함 ")).toList();
    }

    private static List<String> notErp(List<String> rows) {
        List<String> erp = ErpTables.ALL.stream().map(ErpTables.Table::name).toList();
        return rows.stream().filter(row -> !erp.contains(row.split(" ")[0])).toList();
    }

    /** Each table's rows of one project, whichever order their columns are in. */
    private static List<String> rowsOf(String database, String project) throws SQLException {
        return ErpTables.ALL.stream().filter(one -> !one.name().equals(ErpTables.UNITS)).flatMap(one -> {
            try {
                return query(database, "select '" + one.name() + " ' || count(*) || ' ' || coalesce(md5(string_agg(to_jsonb(t)::text, '|' order by "
                    + "to_jsonb(t)::text)), '') from " + one.name() + " t where t." + one.scope()
                    .replace("current_setting('" + ErpTables.CHOSEN + "')", "'" + project + "'")).stream();
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }).toList();
    }
}
