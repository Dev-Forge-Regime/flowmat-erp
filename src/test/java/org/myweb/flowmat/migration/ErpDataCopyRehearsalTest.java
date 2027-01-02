package org.myweb.flowmat.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.myweb.flowmat.migration.Comparison.FigureCheck;
import org.myweb.flowmat.migration.ErpDataCopy.Mode;
import org.myweb.flowmat.migration.ErpDataCopy.Options;
import org.myweb.flowmat.migration.ErpDataCopy.Refused;

/**
 * A rehearsal of moving companies out of FlowMat (docs/data-copy.md) with made-up records only: FlowMat's own tables on one side,
 * this service's migrations on the other, in databases of a throwaway container.
 */
class ErpDataCopyRehearsalTest extends Rehearsal {
    @Test
    void aCompanyArrivesWholeAndGoesOnWhereItWas() throws Exception {
        String target = fresh("erp_empty");
        List<String> before = everyRow("flowmat");
        Output copied = copy("flowmat", target, COMPANY);
        assertThat(copied.result().agrees()).as(copied.text()).isTrue();
        assertThat(everyRow("flowmat")).as("FlowMat is only read").isEqualTo(before);
        // The made-up records reach every table that is copied, so none is copied without having been tried.
        assertThat(copied.result().tables()).allSatisfy(one -> assertThat(one.source()).as(one.table()).isPositive());
        assertThat(query(target, "select count(*) from unit_master where unit_id = 'unit_roll'")).containsExactly("1");
        for (Comparison.TableCheck one : copied.result().tables()) {
            assertThat(query(target, "select count(*) from " + one.table())).as("nobody else's rows in " + one.table())
                .containsExactly(String.valueOf(one.target()));
        }
        assertThat(query(target, "select count(*) from outbox_event")).containsExactly("0");
        assertThat(copied.text()).contains("[재고 (품목 · 장소 · LOT)]", COMPANY + " · FLOUR · RM · F-1: 수량 55, 예약 0, 가용 55",
            COMPANY + ": " + company.closed + "까지 마감", COMPANY + " · 수주: 3건, 다음 SO-0004", "결과: 두 쪽이 같다.",
            "FlowMat이 아직 보내지 않은 알림");

        Map<String, String> numbers = figure(copied.result(), "다음 문서 번호").source();
        try (RunningService erp = new RunningService(url(target), POSTGRES.getUsername(), POSTGRES.getPassword(), true)) {
            signUp(target);
            // The lists the company works by say what FlowMat's said, and the check's figures are those.
            assertThat(erp.get("/receivables?projectId=" + COMPANY)).isEqualTo(receivables);
            assertThat(erp.get("/payables?projectId=" + COMPANY)).isEqualTo(payables);
            assertFigures(figure(copied.result(), "받을 돈 (거래처)"), receivables, "received");
            assertFigures(figure(copied.result(), "줄 돈 (거래처)"), payables, "paid");

            goesOn(company.at(erp), erp, numbers, target);
        }
        assertThat(query(target, "select count(*) from inventory v where quantity <> (select coalesce(sum(quantity_delta), 0) "
            + "from inventory_transaction t where t.inventory_id = v.inventory_id)")).containsExactly("0");
    }

    /** New documents on top of the copied ones. */
    private static void goesOn(MadeUpCompany here, RunningService erp, Map<String, String> numbers, String target) throws SQLException {
        LocalDate today = here.today;
        // The rest of an order that FlowMat shipped a part of, from what was held for it there.
        String order = query(target, "select sales_order_id from sales_order_line where line_id = '" + here.openOrderLine + "'").get(0);
        int onShelf = Integer.parseInt(stock(target, here.shelf));
        JsonNode shipment = here.ship(erp.get("/sales-orders/" + order), today, 6);
        assertThat(stock(target, here.shelf)).isEqualTo(String.valueOf(onShelf - 6));
        assertNext(numbers, "출하", shipment.path("shipmentNumber"));
        JsonNode invoice = here.invoice(here.bakery, today, shipment);
        assertNext(numbers, "매출 청구서", invoice.path("invoiceNumber"));
        assertThat(balance(erp, "/receivables", here.bakery)).isEqualByComparingTo(amount(receivables, here.bakery, "balance")
            .add(new BigDecimal("9900")));
        JsonNode received = erp.post("/customer-payments", here.with("partnerId", here.bakery, "receivedOn", today.toString(), "amount", 9900,
            "method", "cash", "allocations",
            List.of(Map.of("invoiceId", invoice.path("invoiceId").asText(), "amount", 9900))));
        assertNext(numbers, "입금", received.path("paymentNumber"));
        assertThat(balance(erp, "/receivables", here.bakery)).isEqualByComparingTo(amount(receivables, here.bakery, "balance"));

        // The rest of a purchase order FlowMat received a part of.
        JsonNode filled = here.receive(here.openPurchase, here.openPurchaseLine, 25, null);
        assertThat(filled.path("status").asText()).isEqualTo("received");
        assertNext(numbers, "발주", here.purchase(here.roll, 1, 1).path("orderNumber"));
        assertNext(numbers, "수주", here.order(here.cafe, today, 1, 1700).path("orderNumber"));
        String flour = stock(target, here.flourLot);
        here.move(here.flourLot, "issue", 5);
        assertThat(new BigDecimal(stock(target, here.flourLot))).isEqualByComparingTo(new BigDecimal(flour).subtract(BigDecimal.valueOf(5)));

        // The month closed in FlowMat is closed here.
        JsonNode refusal = erp.send("POST", "/customer-payments", here.with("partnerId", here.bakery, "receivedOn", here.last.toString(),
            "amount", 1, "method", "cash"), 409);
        assertThat(refusal.asText()).contains("Closed through " + here.closed);
    }

    @Test
    void theCheckNamesAMissingRowAndADifferentAmount() throws Exception {
        String whole = fresh("erp_empty");
        assertThat(copy("flowmat", whole, COMPANY).result().agrees()).isTrue();
        assertThat(verify("flowmat", whole, COMPANY).result().agrees()).isTrue();

        record Damage(String sql, String table, String figure) {
        }
        List<Damage> damages = List.of(
            new Damage("delete from inventory_transaction where inventory_transaction_id = (select min(inventory_transaction_id) "
                + "from inventory_transaction where quantity_delta <> 0)", "inventory_transaction", "재고와 수불부 합계 (맞지 않는 재고만)"),
            new Damage("update inventory set quantity = quantity + 1, available_quantity = available_quantity + 1 where inventory_id = '" + company.shelf + "'", "inventory",
                "재고 (품목 · 장소 · LOT)"),
            new Damage("update sales_invoice set total_amount = total_amount + 1, tax_amount = tax_amount + 1 where status = 'issued'",
                "sales_invoice", "받을 돈 (거래처)"),
            new Damage("delete from supplier_payment_allocation where released_at is null", "supplier_payment_allocation", "줄 돈 (거래처)"),
            new Damage("delete from billing_period_close", "billing_period_close", "마감한 달"),
            new Damage("delete from company_expense", "company_expense", "다음 문서 번호"),
            new Damage("update item set item_desc = 'x' where item_code = 'FLOUR'", "item", null));
        for (Damage damage : damages) {
            String damaged = fresh(whole);
            run(damaged, damage.sql());
            Output found = verify("flowmat", damaged, COMPANY);
            assertThat(found.result().agrees()).as(damage.sql()).isFalse();
            assertThat(found.result().tables().stream().filter(one -> !one.ok()).map(Comparison.TableCheck::table)).containsExactly(damage.table());
            assertThat(found.result().figures().stream().filter(one -> !one.different().isEmpty()).map(FigureCheck::title))
                .as(damage.sql()).contains(damage.figure() == null ? new String[0] : new String[] {damage.figure()})
                .hasSizeGreaterThanOrEqualTo(damage.figure() == null ? 0 : 1);
            assertThat(found.text()).contains("결과: 두 쪽이 다르다. 전환하면 안 된다.");
        }
    }

    /** A fault FlowMat's records had before is copied as it is, and said. */
    @Test
    void whatWasWrongInFlowMatIsCopiedAndNamed() throws Exception {
        String source = fresh("flowmat");
        run(source, "update inventory set quantity = quantity + 1, available_quantity = available_quantity + 1 where inventory_id = '"
            + company.shelf + "'", "update sales_order set order_number = 'SO-0004' where order_number = 'SO-0002' and project_id = '" + COMPANY + "'");
        Output copied = copy(source, fresh("erp_empty"), COMPANY);
        assertThat(copied.result().same()).isTrue();
        assertThat(copied.result().agrees()).isFalse();
        assertThat(copied.text()).contains("재고와 수불부가 다르다", "다음 번호를 이미 쓴 문서가 있다", "먼저 확인할 것이 있다");
    }

    @Test
    void severalProjectsComeTogetherAndOnlyOnceIntoAnEmptyDatabase() throws Exception {
        String target = fresh("erp_empty");
        assertThat(copy("flowmat", target, COMPANY, OTHER).result().agrees()).isTrue();
        assertThat(query(target, "select distinct project_id from sales_order order by 1")).containsExactly(COMPANY, OTHER);
        List<String> rows = everyRow(target);
        assertThatThrownBy(() -> copy("flowmat", target, OTHER)).isInstanceOf(Refused.class).hasMessageContaining("대상에 이미 기록이 있다")
            .hasMessageContaining("partner");
        assertThat(everyRow(target)).isEqualTo(rows);
    }

    @Test
    void aProjectThatHasToWaitIsRefusedWithWhatStandsInTheWay() throws Exception {
        String target = fresh("erp_empty");
        List<String> empty = everyRow(target);
        assertThatThrownBy(() -> copy("flowmat", target, COMPANY, FACTORY)).isInstanceOf(Refused.class)
            .hasMessageContaining(FACTORY + ": 생산을 쓴다 — 작업지시 1건(work_order)").hasMessageNotContaining(COMPANY + ":");
        assertThatThrownBy(() -> copy("flowmat", target, "prj-none")).isInstanceOf(Refused.class).hasMessageContaining("prj-none: FlowMat에 없는");

        String source = fresh("flowmat");
        String of = " values ('x', '" + OTHER + "', ";
        run(source, "insert into production_run (production_run_id, project_id, run_number, planned_output_qty)" + of + "'R-1', 1)",
            "insert into lot_trace (lot_trace_id, project_id, parent_lot_id, child_lot_id, production_run_id)" + of + "'a', 'b', 'x')",
            "insert into quality_inspection (inspection_id, project_id)" + " values ('x', '" + OTHER + "')",
            "insert into opportunity (opportunity_id, project_id, opportunity_number, partner_id, title, stage, version, created_by, created_at)"
                + of + "'OPP-1', 'p', 't', 'won', 0, 'u', now())",
            "insert into integration_job (job_id, project_id, name, kind, profile_version_id, operation_id, mapping_json)"
                + of + "'n', 'pull_items', 'v', 'o', '{}')",
            "update project set deleted_yn = 'Y' where project_id = '" + FACTORY + "'");
        assertThatThrownBy(() -> copy(source, target, OTHER, FACTORY)).isInstanceOf(Refused.class).hasMessageContainingAll(
            OTHER + ": 생산을 쓴다 — 생산 실행 1건(production_run), 생산이 남긴 LOT 계보 1건(lot_trace)", "검사 기록 1건", "영업 기회 1건",
            "연동 작업 1건", FACTORY + ": FlowMat에서 삭제한");
        assertThat(everyRow(target)).isEqualTo(empty);
    }

    @Test
    void aCopyThatStopsHalfwayLeavesNothingAndCanBeStartedAgain() throws Exception {
        String target = fresh("erp_empty");
        List<String> empty = everyRow(target);
        run(target, "alter table purchase_invoice add constraint stops check (total_amount < 0)");
        assertThatThrownBy(() -> copy("flowmat", target, COMPANY)).isInstanceOf(SQLException.class).hasMessageContaining("purchase_invoice 표를 옮기다 멈췄다");
        assertThat(everyRow(target)).isEqualTo(empty);
        run(target, "alter table purchase_invoice drop constraint stops");
        assertThat(copy("flowmat", target, COMPANY).result().agrees()).isTrue();
    }

    @Test
    void aServiceThatIsWritingIsWaitedForAndThenRefused() throws Exception {
        String target = fresh("erp_empty");
        try (Connection writer = connect(target); Statement statement = writer.createStatement()) {
            writer.setAutoCommit(false);
            statement.execute("insert into inventory_setting (project_id, updated_by, updated_at) values ('p', 'u', now())");
            assertThatThrownBy(() -> copy("flowmat", target, COMPANY)).isInstanceOf(SQLException.class).hasMessageContaining("lock timeout");
            writer.rollback();
        }
        assertThat(copy("flowmat", target, COMPANY).result().agrees()).isTrue();
    }

    /** FlowMat's ADR-124: first the mark, then the copy, which keeps the mark and the project's records as they are until it is done. */
    @Test
    void aCopyNeedsTheMarkAndHoldsTheProjectButNoOtherCompany() throws Exception {
        String source = fresh("flowmat");
        unmark(source, OTHER);
        String target = fresh("erp_empty");
        List<String> empty = everyRow(target);
        assertThatThrownBy(() -> copy(source, target, COMPANY, OTHER)).isInstanceOf(Refused.class).hasMessageContaining("표시되지 않은 프로젝트가 있다: " + OTHER + ".");
        String older = fresh("flowmat");
        run(older, "drop table project_product_move");
        assertThatThrownBy(() -> copy(older, target, COMPANY)).isInstanceOf(Refused.class).hasMessageContaining("V200 전의 판");
        assertThat(everyRow(target)).isEqualTo(empty);

        CompletableFuture<Output> copying;
        try (Connection busy = connect(target); Statement statement = busy.createStatement()) {
            // The service's side is in use, so the copy waits there, with FlowMat's side taken.
            busy.setAutoCommit(false);
            statement.execute("lock table partner in row exclusive mode");
            copying = CompletableFuture.supplyAsync(() -> {
                try {
                    return copy(source, target, COMPANY);
                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            });
            untilItWaits(target);
            otherCompanyWrites(source);
            theProjectIsHeld(source);
            busy.rollback();
        }
        Output copied = copying.get(60, TimeUnit.SECONDS);
        assertThat(copied.result().agrees()).as(copied.text()).isTrue();
    }

    @Test
    void theWrongDatabasesAreRefused() throws Exception {
        String target = fresh("erp_empty");
        assertThatThrownBy(() -> copy(target, target, COMPANY)).isInstanceOf(Refused.class).hasMessageContaining("원본이 FlowMat의 DB가 아니다");
        assertThatThrownBy(() -> ErpDataCopy.run(options(Mode.COPY, "flowmat", "flowmat", COMPANY), quiet())).isInstanceOf(Refused.class)
            .hasMessageContaining("대상이 FlowMat의 DB로 보인다");
        // A column or a table only one side has would be lost without a word.
        String newer = fresh("flowmat");
        run(newer, "alter table sales_order add column added_later text");
        assertThatThrownBy(() -> copy(newer, target, COMPANY)).isInstanceOf(Refused.class).hasMessageContaining("sales_order 표의 칼럼이 다르다");
        run(target, "create table added_here (id text)");
        assertThatThrownBy(() -> copy("flowmat", target, COMPANY)).isInstanceOf(Refused.class).hasMessageContaining("[added_here]");
    }

    @Test
    void theCommandLineSaysWhatIsMissing() {
        String[] whole = {"copy", "--projects=a, b,a", "--source-url=jdbc:s", "--source-user=r", "--target-url=jdbc:t", "--target-user=w"};
        Options options = ErpDataCopy.parse(whole, Map.of("ERP_COPY_SOURCE_PASSWORD", "s"));
        assertThat(options).isEqualTo(new Options(Mode.COPY, List.of("a", "b"), "jdbc:s", "r", "s", "jdbc:t", "w", ""));
        for (String[] wrong : new String[][] {{}, {"copy"}, {"drop"}, {"copy", "verify"}, {"copy", "--projects=,", whole[2], whole[3], whole[4], whole[5]},
            {"copy", whole[1], whole[2], whole[3], whole[4], whole[5], "--force=yes"}}) {
            assertThatThrownBy(() -> ErpDataCopy.parse(wrong, Map.of())).as(String.join(" ", wrong)).isInstanceOf(Refused.class);
        }
    }
}
