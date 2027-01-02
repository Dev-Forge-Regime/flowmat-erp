package org.myweb.flowmat.migration;

import java.util.List;
import java.util.Set;

/** The tables of a project's ERP records, in the order their keys allow them to be written; the same columns in FlowMat and here. */
final class ErpTables {
    /** The chosen projects, put on both connections with {@code set_config}; COPY takes no parameters. */
    static final String CHOSEN = "erp_copy.projects";
    static final String OF_CHOSEN = "project_id = any(string_to_array(current_setting('" + CHOSEN + "'), ','))";

    /** Shared by every project of FlowMat, so copied whole, in place of those V2 puts in. */
    static final String UNITS = "unit_master";

    /** FlowMat's own sweep opens and closes these, so they say nothing about whether someone worked there. */
    static final String ALERTS = "stock_alert";

    /** Written by the copy: what it left in FlowMat. */
    static final String LEFT = "flowmat_copy";

    /** What FlowMat sent or still has to send: it goes on sending its own, and here they would be sent twice. And the copy's own note. */
    static final Set<String> NOT_COPIED = Set.of("outbox_event", "outbox_delivery", LEFT);

    /**
     * The ledger and the records beside it: the modules' code adds rows to these and never changes or deletes one. {@code lot_trace}
     * is not among them, since FlowMat's production takes its rows away again.
     */
    static final Set<String> ONLY_GROW = Set.of("inventory_transaction", "item_cost_history", "item_disposal_cost_history",
        "bom_effectivity_change", "lot_status_event", "purchase_receipt", "purchase_return", "purchase_order_date_change",
        "purchase_credit_change", "purchase_cost_share", "sales_order_date_change", "sales_order_purchase", "sales_order_reservation_request",
        "sales_shipment_line", "billing_period_close", "sales_invoice_line", "sales_credit_note_line", "sales_credit_note_allowance",
        "payment_release", "purchase_invoice_line", "purchase_credit_note_line", "supplier_payment_release", "unbilled_receipt_close");

    /**
     * @param parent the table that says which project a row is of; null when the row says so itself
     * @param parentKey the column that names the parent's row, called the same in both
     */
    record Table(String name, String parent, String parentKey) {
        /** Which rows are the chosen projects'. Starts with a column of the table, so an alias can go before it; not for the units. */
        String scope() {
            if (name.equals(UNITS)) {
                return "true";
            }
            return parent == null ? OF_CHOSEN : parentKey + " in (select " + parentKey + " from " + parent + " where " + OF_CHOSEN + ")";
        }
    }

    private ErpTables() {
    }

    static final List<Table> ALL = List.of(
        own(UNITS), own("item"), of("item_setup_attributes", "item", "item_id"), own("item_cost_history"),
        of("item_disposal_cost", "item", "item_id"), own("item_disposal_cost_history"),
        own("bom_header"), of("bom_line", "bom_header", "bom_id"), of("bom_effectivity_change", "bom_header", "bom_id"),
        own("partner"), own("supplier"), own("supplier_item"),
        // Stock.
        own("storage_location"), own("place_safety_stock"), own("inventory_setting"), own("inventory"), own("lot_master"),
        own("lot_status_event"), own("lot_trace"), own("inventory_transaction"), own("inventory_count_plan"),
        of("inventory_count_plan_line", "inventory_count_plan", "plan_id"), own("warehouse_task"), own("stock_alert"),
        // Buying.
        own("purchase_setting"), own("purchase_approval_step"), own("purchase_order"),
        of("purchase_order_line", "purchase_order", "purchase_order_id"), of("purchase_order_approval", "purchase_order", "purchase_order_id"),
        of("purchase_order_date_change", "purchase_order", "purchase_order_id"), of("purchase_receipt", "purchase_order", "purchase_order_id"),
        of("purchase_return", "purchase_order", "purchase_order_id"), of("purchase_credit", "purchase_order", "purchase_order_id"),
        of("purchase_credit_change", "purchase_order", "purchase_order_id"), own("purchase_cost"),
        of("purchase_cost_share", "purchase_cost", "cost_id"),
        // Selling.
        own("sales_price"), own("sales_price_tier"), own("customer_item_code"), own("sales_order"),
        of("sales_order_line", "sales_order", "sales_order_id"), own("sales_order_date_change"), own("sales_order_purchase"),
        own("sales_order_reservation"), own("sales_order_reservation_request"), own("sales_shipment"),
        of("sales_shipment_line", "sales_shipment", "shipment_id"), own("sales_return"),
        // Money in.
        own("billing_profile"), own("accounting_profile"), own("billing_period_close"), own("sales_invoice"),
        of("sales_invoice_line", "sales_invoice", "invoice_id"), own("invoiced_shipment"), own("sales_credit_note"),
        of("sales_credit_note_line", "sales_credit_note", "credit_note_id"),
        of("sales_credit_note_allowance", "sales_credit_note", "credit_note_id"), own("credited_return"), own("sales_write_off"),
        own("customer_payment"), own("payment_allocation"), own("payment_release"), own("customer_refund"), own("collection_contact"),
        own("bank_depositor_memory"),
        // Money out.
        own("purchase_invoice"), of("purchase_invoice_line", "purchase_invoice", "invoice_id"), own("invoiced_receipt"),
        own("unbilled_receipt_close"), own("purchase_credit_note"),
        of("purchase_credit_note_line", "purchase_credit_note", "credit_note_id"), own("purchase_credit_note_credit"),
        own("supplier_payment"), own("supplier_payment_allocation"), own("supplier_payment_credit"), own("supplier_payment_release"),
        own("supplier_refund"), own("bank_payee_memory"), own("expense_plan"), own("company_expense"));

    private static Table own(String name) {
        return new Table(name, null, null);
    }

    private static Table of(String name, String parent, String key) {
        return new Table(name, parent, key);
    }
}
