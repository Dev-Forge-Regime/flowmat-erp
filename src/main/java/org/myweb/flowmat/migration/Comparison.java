package org.myweb.flowmat.migration;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The chosen projects' records on both sides. Every table by its rows and a checksum over every column; and, so that an owner can
 * see what it means, the figures a company goes by.
 */
final class Comparison {
    private static final int SHOWN = 20;

    /** Rows of a table on both sides, and whether their contents are the same too. */
    record TableCheck(String table, long source, long target, boolean sameContent) {
        boolean ok() {
            return source == target && sameContent;
        }
    }

    /**
     * One figure on both sides, by what it is of.
     *
     * @param wrong what is not right on either side though both say the same, such as stock its ledger does not add up to
     */
    record FigureCheck(String title, Map<String, String> source, Map<String, String> target, List<String> wrong) {
        List<String> different() {
            TreeSet<String> keys = new TreeSet<>(source.keySet());
            keys.addAll(target.keySet());
            return keys.stream().filter(key -> !source.getOrDefault(key, "").equals(target.getOrDefault(key, ""))).toList();
        }
    }

    record Result(List<TableCheck> tables, List<FigureCheck> figures) {
        /** The target has what the source has. */
        boolean same() {
            return tables.stream().allMatch(TableCheck::ok) && figures.stream().allMatch(one -> one.different().isEmpty());
        }

        /** And nothing in it was wrong before. */
        boolean agrees() {
            return same() && figures.stream().allMatch(one -> one.wrong().isEmpty());
        }

        long rows() {
            return tables.stream().mapToLong(TableCheck::source).sum();
        }
    }

    /** @param sql gives what it is of, its value, and what is wrong with it or null */
    private record Figure(String title, String sql) {
    }

    private static final List<Figure> FIGURES = List.of(
        new Figure("재고 (품목 · 장소 · LOT)", """
            select v.project_id || ' · ' || coalesce(i.item_code, v.item_id) || ' · ' || coalesce(nullif(v.location, ''), '(장소 없음)') || ' · '
                   || coalesce(l.lot_no, v.lot_no, '(LOT 없음)'),
                   '수량 ' || n(sum(v.quantity)) || ', 예약 ' || n(sum(v.reserved_quantity)) || ', 가용 ' || n(sum(v.available_quantity)), null
            from inventory v left join item i on i.item_id = v.item_id left join lot_master l on l.lot_id = v.lot_id
            where v.{chosen} group by 1"""),
        new Figure("재고와 수불부 합계 (맞지 않는 재고만)", """
            select v.project_id || ' · ' || coalesce(i.item_code, v.item_id) || ' · ' || coalesce(nullif(v.location, ''), '(장소 없음)')
                   || ' [' || v.inventory_id || ']',
                   '재고 ' || n(v.quantity) || ', 수불부 ' || n(coalesce(t.total, 0)), '재고와 수불부가 다르다'
            from inventory v left join item i on i.item_id = v.item_id
            left join (select inventory_id, sum(quantity_delta) total from inventory_transaction where {chosen} group by 1) t
                on t.inventory_id = v.inventory_id
            where v.{chosen} and coalesce(v.quantity, 0) <> coalesce(t.total, 0)"""),
        // As the service's own lists work them out (ReceivableService, PayableService).
        new Figure("받을 돈 (거래처)", owed("받음", "sales_invoice", "issued", "customer_payment", "payment_allocation", "customer_refund", "issued",
            "sales_credit_note", "total_amount", "sales_write_off", "amount")),
        new Figure("줄 돈 (거래처)", owed("지급", "purchase_invoice", "recorded", "supplier_payment", "supplier_payment_allocation", "supplier_refund",
            "recorded", "purchase_credit_note", "total_amount")),
        new Figure("마감한 달", """
            select distinct on (project_id) project_id, coalesce(to_char(closed_through, 'YYYY-MM') || '까지 마감', '마감한 달 없음'), null
            from billing_period_close where {chosen} order by project_id, seq desc"""),
        new Figure("다음 문서 번호", numbers()));

    private Comparison() {
    }

    /**
     * What a partner was billed, less what was taken off; what was paid on that; and money on no bill yet.
     *
     * @param off the documents that take something off an invoice, each followed by the column of its amount
     */
    private static String owed(String paid, String invoice, String standing, String payment, String allocation, String refund, String refunded,
                               String... off) {
        String onInvoice = " x join " + invoice + " i using (invoice_id) where i.{chosen} and i.status = '" + standing + "' and ";
        String onPayment = " x join " + payment + " r using (payment_id) where r.{chosen} and r.status = 'recorded' and ";
        StringBuilder takenOff = new StringBuilder();
        for (int at = 0; at < off.length; at += 2) {
            takenOff.append(" union all select i.project_id, i.partner_id, -x.").append(off[at + 1]).append(", 0, 0 from ").append(off[at])
                .append(onInvoice).append("x.status = '").append(standing).append("'");
        }
        return "select m.project_id || ' · ' || coalesce(p.partner_name, '(거래처 없음)') || ' [' || m.partner_id || ']', '청구 ' || n(sum(billed)) || ', "
            + paid + " ' || n(sum(paid)) || ', 잔액 ' || n(sum(billed - paid)) || ', 아직 배분 안 함 ' || n(sum(loose)), null from ("
            + "select project_id, partner_id, total_amount billed, 0 paid, 0 loose from " + invoice + " where {chosen} and status = '" + standing + "'"
            + takenOff
            + " union all select i.project_id, i.partner_id, 0, x.amount, 0 from " + allocation + onInvoice + "x.released_at is null"
            + " union all select project_id, partner_id, 0, 0, amount from " + payment + " where {chosen} and status = 'recorded'"
            + " union all select r.project_id, r.partner_id, 0, 0, -x.amount from " + allocation + onPayment + "x.released_at is null"
            + " union all select r.project_id, r.partner_id, 0, 0, -x.amount from " + refund + onPayment + "x.status = '" + refunded + "'"
            + ") m left join partner p on p.partner_id = m.partner_id group by m.project_id, m.partner_id, p.partner_name";
    }

    /** The service gives the number after the count of the project's documents, cancelled ones too; so that number has to be free. */
    private static String numbers() {
        String[][] documents = {{"발주", "purchase_order", "order_number", "PO"}, {"구매 부대비용", "purchase_cost", "cost_number", "PC"},
            {"수주", "sales_order", "order_number", "SO"}, {"출하", "sales_shipment", "shipment_number", "SH"},
            {"판매 반품", "sales_return", "return_number", "RT"}, {"매출 청구서", "sales_invoice", "invoice_number", "INV"},
            {"매출 대변전표", "sales_credit_note", "credit_number", "CN"}, {"대손", "sales_write_off", "write_off_number", "WO"},
            {"입금", "customer_payment", "payment_number", "RCV"}, {"고객 환불", "customer_refund", "refund_number", "RF"},
            {"매입 청구서", "purchase_invoice", "invoice_number", "PIN"}, {"매입 대변전표", "purchase_credit_note", "credit_number", "PCN"},
            {"지급", "supplier_payment", "payment_number", "PAY"}, {"공급처 환불", "supplier_refund", "refund_number", "SRF"},
            {"회사 비용", "company_expense", "expense_number", "EX"}, {"창고 작업", "warehouse_task", "task_no", "WT"}};
        List<String> each = new ArrayList<>();
        for (String[] one : documents) {
            String next = "'" + one[3] + "-' || lpad((count(*) + 1)::text, greatest(4, length((count(*) + 1)::text)), '0')";
            each.add("select project_id || ' · " + one[0] + "', count(*) || '건, 다음 " + "' || " + next
                + ", case when " + next + " = any(array_agg(" + one[2] + "::text)) then '다음 번호를 이미 쓴 문서가 있다' end from " + one[1]
                + " where {chosen} group by project_id");
        }
        return String.join(" union all ", each);
    }

    /** @param columns by table, the same on both sides */
    static Result compare(Connection source, Connection target, List<ErpTables.Table> compared, Map<String, List<String>> columns)
        throws SQLException {
        List<TableCheck> tables = new ArrayList<>();
        for (ErpTables.Table table : compared) {
            Content left = content(source, table, columns.get(table.name()));
            Content right = content(target, table, columns.get(table.name()));
            tables.add(new TableCheck(table.name(), left.rows(), right.rows(), left.sum().equals(right.sum())));
        }
        List<FigureCheck> figures = new ArrayList<>();
        for (Figure figure : FIGURES) {
            List<String> wrong = new ArrayList<>();
            figures.add(new FigureCheck(figure.title(), values(source, figure.sql(), wrong), values(target, figure.sql(), new ArrayList<>()), wrong));
        }
        return new Result(tables, figures);
    }

    /** A table's rows of the chosen projects, and a sum over every column of them. */
    record Content(long rows, BigDecimal sum) {
    }

    static Content content(Connection connection, ErpTables.Table table, List<String> columns) throws SQLException {
        // The sum does not depend on the order the rows are read in, and needs no memory for them.
        String sql = "select count(*), coalesce(sum(('x' || substr(md5(row(" + String.join(", ", columns)
            + ")::text), 1, 15))::bit(60)::bigint::numeric), 0) from " + table.name() + " where " + table.scope();
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return new Content(rows.getLong(1), rows.getBigDecimal(2));
        }
    }

    private static Map<String, String> values(Connection connection, String figure, List<String> wrong) throws SQLException {
        String sql = figure.replace("{chosen}", ErpTables.OF_CHOSEN).replaceAll("\\bn\\(", "trim_scale(");
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            Map<String, String> found = new TreeMap<>();
            while (rows.next()) {
                found.put(rows.getString(1), rows.getString(2));
                if (rows.getString(3) != null) {
                    wrong.add(rows.getString(1) + ": " + rows.getString(3) + " (" + rows.getString(2) + ")");
                }
            }
            return found;
        }
    }

    static void print(Result result, PrintStream out) {
        out.println();
        out.println("[표마다 건수와 내용]");
        int empty = 0;
        for (TableCheck one : result.tables()) {
            if (one.ok() && one.source() == 0) {
                empty++;
                continue;
            }
            out.printf("  %-4s %-34s FlowMat %,d건, 새 서비스 %,d건%s%n", one.ok() ? "같음" : "다름", one.table(), one.source(), one.target(),
                one.source() == one.target() && !one.sameContent() ? " — 건수는 같지만 내용이 다르다" : "");
        }
        out.println("  양쪽 다 빈 표 " + empty + "개");
        for (FigureCheck one : result.figures()) {
            List<String> different = one.different();
            out.println();
            out.println("[" + one.title() + "] " + one.source().size() + "줄, 다른 줄 " + different.size());
            different.stream().limit(SHOWN).forEach(key -> out.println("  다름 " + key + "\n         FlowMat:    "
                + one.source().getOrDefault(key, "(없음)") + "\n         새 서비스: " + one.target().getOrDefault(key, "(없음)")));
            one.source().entrySet().stream().filter(entry -> !different.contains(entry.getKey())).limit(SHOWN)
                .forEach(entry -> out.println("  같음 " + entry.getKey() + ": " + entry.getValue()));
            one.wrong().stream().limit(SHOWN).forEach(line -> out.println("  확인 필요 " + line));
            if (one.source().size() > SHOWN || different.size() > SHOWN) {
                out.println("  … 각각 " + SHOWN + "줄까지만 보인다. 비교는 모두 했다.");
            }
        }
        out.println();
        if (!result.same()) {
            out.println("결과: 두 쪽이 다르다. 전환하면 안 된다.");
        } else if (!result.agrees()) {
            out.println("결과: 두 쪽은 같지만, FlowMat의 기록에 먼저 확인할 것이 있다(위의 '확인 필요').");
        } else {
            out.println("결과: 두 쪽이 같다.");
        }
    }
}
