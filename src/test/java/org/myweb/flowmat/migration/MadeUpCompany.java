package org.myweb.flowmat.migration;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A few months of a made-up company, entered through the service itself. Its code is FlowMat's, so on FlowMat's tables it leaves
 * the rows FlowMat would: LOTs, receipts and shipments in parts, returns, credit notes, payments on several invoices, releases,
 * refunds, a write-off, a closed month, opening stock, a count, a reversal and cancelled documents.
 */
final class MadeUpCompany {
    final String project;
    final LocalDate today;
    final LocalDate last;
    final YearMonth closed;
    private final RunningService erp;
    String bakery;
    String cafe;
    String mill;
    String flour;
    String bread;
    String roll;
    String shelf;
    String flourLot;
    String openOrderLine;
    String openPurchase;
    String openPurchaseLine;

    MadeUpCompany(RunningService erp, String project, LocalDate today) {
        this.erp = erp;
        this.project = project;
        this.today = today;
        this.last = today.withDayOfMonth(1).minusDays(3);
        this.closed = YearMonth.from(last);
    }

    /** Just enough to be someone else's records. */
    MadeUpCompany small() {
        bakery = partner("Other Bakery", true, false);
        bread = item("BREAD", "bread", "finished_good", "unit_ea", "N");
        shelf = open(bread, 7, "FG");
        sell(bakery, today, 2, 100);
        return this;
    }

    MadeUpCompany write() {
        masters();
        stock();
        buy();
        sellAndCollect();
        erp.post("/period-closes", with("throughMonth", closed.toString()));
        // After the close: what is still open when the company moves.
        JsonNode open = order(bakery, today, 10, 1500);
        openOrderLine = open.path("lines").get(0).path("lineId").asText();
        erp.post("/sales-order-reservations", body("salesOrderId", open.path("salesOrderId").asText(), "lines",
            List.of(Map.of("orderLineId", openOrderLine, "inventoryId", shelf, "quantity", 6))));
        ship(open, today, 4);
        String order = "/sales-orders/" + open.path("salesOrderId").asText();
        erp.post(order + "/due-dates", Map.of("expectedVersion", erp.get(order).path("version").asLong(), "dueDate", today.plusDays(9).toString(), "reason", "Asked for later"));
        erp.post(order + "/purchases",
            body("seen", 0, "lines", List.of(Map.of("supplierId", mill, "itemId", bread, "quantity", 3))));
        return this;
    }

    private void masters() {
        erp.put("/billing-profiles/" + project, Map.of("companyName", "한빛제과, \"본점\"", "businessNumber", "123-45-67891", "address",
            "1층\n2층\\뒤"));
        erp.put("/inventory-settings", with("storageConditionPolicy", "warn"));
        bakery = partner("동네빵집 | 1호", true, false);
        cafe = partner("Cafe", true, false);
        mill = partner("Mill", false, true);
        flour = item("FLOUR", "밀가루", "raw_material", "unit_kg", "Y");
        bread = item("BREAD", "bread", "finished_good", "unit_ea", "N");
        roll = item("WRAP", "포장지", "raw_material", "unit_roll", "N");
        for (String place : List.of("RM", "FG", "SHOP")) {
            erp.post("/storage-locations", with("locationCode", place, "locationName", place + " 창고", "locationType", "warehouse"));
        }
        String bom = erp.post("/boms", with("targetItemId", bread, "bomName", "Bread", "baseQuantity", 1, "baseUnit", "ea"))
            .path("bomId").asText();
        erp.post("/boms/" + bom + "/lines", Map.of("childItemId", flour, "quantity", new BigDecimal("0.35"), "unit", "kg"));
        erp.post("/sales-prices", with("partnerId", bakery, "itemId", bread, "unitPrice", 1500));
        erp.post("/sales-prices/tiers", with("partnerId", bakery, "itemId", bread, "minQuantity", 100, "validFrom", today.toString(),
            "unitPrice", 1300));
        erp.post("/customer-item-codes", with("partnerId", bakery, "itemId", bread, "customerItemCode", "B-100"));
    }

    private void stock() {
        // Opening stock, by hand and from a file with LOTs, then what is put right afterwards.
        shelf = open(bread, 500, "FG");
        String rolls = open(roll, 12, "RM");
        erp.post("/inventories/import", with("dryRun", false, "note", "Opening stock", "rows", List.of(
            Map.of("itemCode", "FLOUR", "location", "RM", "lotNo", "F-OPEN", "quantity", "20.5", "expiryDate", today.plusDays(200).toString()),
            Map.of("itemCode", "FLOUR", "location", "RM", "lotNo", "F-OLD", "quantity", "3", "expiryDate", today.plusDays(5).toString()))));
        erp.post("/inventory-counts", with("note", "Month end", "lines",
            List.of(Map.of("inventoryId", rolls, "countedQuantity", 11))));
        String wrong = move(rolls, "issue", 2).path("inventoryTransactionId").asText();
        erp.post("/inventory-transactions/" + wrong + "/reversal", body("reason", "Wrong item"));
        erp.post("/inventory-transfers", body("fromInventoryId", shelf, "toLocation", "SHOP", "quantity", 20));
        erp.post("/warehouse-tasks", with("taskType", "putaway", "inventoryId", shelf, "quantity", 5, "toLocation", "SHOP"));
        erp.post("/inventory-count-plans", with("blind", false, "inventoryIds", List.of(shelf)));
    }

    private void buy() {
        // Received in two parts, under two LOTs; each part billed on its own.
        JsonNode order = purchase(flour, 100, 800);
        String line = order.path("lines").get(0).path("lineId").asText();
        String path = "/purchase-orders/" + order.path("purchaseOrderId").asText();
        JsonNode first = receive(path, line, 60, "F-1");
        receive(path, line, 30, "F-2");
        flourLot = receipt(first, "F-1").path("inventoryId").asText();
        JsonNode bill = bill(receipt(first, "F-1").path("receiptId").asText(), last);
        JsonNode second = bill(receipt(erp.get(path), "F-2").path("receiptId").asText(), last);
        erp.post("/purchase-costs", with("kind", "freight", "vendorName", "Truck", "incurredOn", last.toString(), "amount", 9000,
            "basis", "quantity", "receiptIds", List.of(receipt(first, "F-1").path("receiptId").asText())));
        JsonNode returned = erp.post(path + "/returns", body("lineId", line, "inventoryId", flourLot, "quantity", 5, "reason", "Wet"));
        String returnId = returned.path("returns").get(0).path("returnId").asText();
        erp.post(path + "/returns/" + returnId + "/credit", Map.of("amount", 4400, "creditNote", "M-7"));
        erp.put(path + "/returns/" + returnId + "/credit", Map.of("amount", 4000, "creditNote", "M-7", "reason", "Recounted"));
        erp.post("/purchase-credit-notes", body("invoiceId", second.path("invoiceId").asText(), "issueDate", last.toString(), "reason",
            "Price", "lines", List.of(Map.of("invoiceLineId", second.path("lines").get(0).path("lineId").asText(), "supplyAmount", 1000)),
            "credits", List.of(Map.of("returnId", returnId, "amount", 1100))));
        erp.post("/supplier-payments", with("partnerId", mill, "paidOn", last.toString(), "amount", 2900, "method", "offset",
            "credits", List.of(Map.of("returnId", returnId, "amount", 2900))));
        // One payment on both bills, with money left over; part of it taken off again, part given back.
        JsonNode paid = erp.post("/supplier-payments", with("partnerId", mill, "paidOn", last.toString(), "amount", 70000, "method",
            "bank_transfer", "allocations", List.of(Map.of("invoiceId", bill.path("invoiceId").asText(), "amount", 40000),
                Map.of("invoiceId", second.path("invoiceId").asText(), "amount", 20000))));
        String payment = "/supplier-payments/" + paid.path("paymentId").asText();
        erp.post(payment + "/releases", body("invoiceId", bill.path("invoiceId").asText(), "amount", 1000));
        erp.post("/supplier-refunds", body("paymentId", paid.path("paymentId").asText(), "refundedOn", last.toString(), "amount", 2500,
            "method", "bank_transfer", "reason", "Paid too much"));
        // Left open: ordered, a part received and not billed.
        JsonNode open = purchase(roll, 40, 250);
        openPurchase = "/purchase-orders/" + open.path("purchaseOrderId").asText();
        openPurchaseLine = open.path("lines").get(0).path("lineId").asText();
        receive(openPurchase, openPurchaseLine, 15, null);
        erp.post("/purchase-orders/" + purchase(roll, 1, 1).path("purchaseOrderId").asText() + "/cancel", Map.of("reason", "Twice"));
        erp.post("/company-expenses", with("spentOn", last.toString(), "category", "rent", "amount", 300000, "method", "bank_transfer"));
    }

    private void sellAndCollect() {
        JsonNode order = order(bakery, last, 30, 1500);
        JsonNode one = ship(order, last, 20);
        JsonNode two = ship(order, last, 10);
        JsonNode invoice = invoice(bakery, last, one);
        JsonNode other = invoice(bakery, last, two);
        String returned = erp.post("/sales-returns", body("shipmentLineId", one.path("lines").get(0).path("lineId").asText(), "quantity", 3,
            "returnedOn", last.toString(), "reason", "Torn", "replace", false)).path("returnId").asText();
        erp.post("/sales-credit-notes", body("invoiceId", invoice.path("invoiceId").asText(), "returnIds", List.of(returned),
            "issueDate", last.toString(), "reason", "Returned"));
        String line = erp.get("/sales-invoices/" + other.path("invoiceId").asText() + "/allowance-lines").get(0).path("invoiceLineId").asText();
        erp.post("/sales-credit-notes", body("invoiceId", other.path("invoiceId").asText(), "issueDate", last.toString(), "reason", "Dented",
            "allowances", List.of(Map.of("invoiceLineId", line, "supplyAmount", 1000))));
        JsonNode received = erp.post("/customer-payments", with("partnerId", bakery, "receivedOn", last.toString(), "amount", 40000,
            "method", "bank_transfer", "allocations", List.of(
                Map.of("invoiceId", invoice.path("invoiceId").asText(), "amount", 20000),
                Map.of("invoiceId", other.path("invoiceId").asText(), "amount", 9000))));
        String payment = received.path("paymentId").asText();
        erp.post("/customer-payments/" + payment + "/releases", body("invoiceId", invoice.path("invoiceId").asText(), "amount", 500));
        erp.post("/customer-refunds", body("paymentId", payment, "refundedOn", last.toString(), "amount", 1500, "method", "bank_transfer",
            "reason", "Overpaid"));
        erp.post("/sales-write-offs", body("invoiceId", invoice.path("invoiceId").asText(), "writtenOffOn", last.toString(), "amount", 50,
            "reason", "Short"));
        erp.post("/collection-contacts", with("partnerId", bakery, "contactedOn", today.toString(), "method", "phone"));
        // Cancelled documents keep their numbers.
        JsonNode dropped = erp.post("/customer-payments", with("partnerId", cafe, "receivedOn", last.toString(), "amount", 10, "method",
            "cash"));
        erp.post("/customer-payments/" + dropped.path("paymentId").asText() + "/cancel", Map.of("reason", "Twice"));
        JsonNode mistaken = invoice(cafe, last, ship(order(cafe, last, 2, 1700), last, 2));
        erp.post("/sales-invoices/" + mistaken.path("invoiceId").asText() + "/cancel", Map.of("reason", "Wrong customer"));
    }

    String partner(String name, boolean customer, boolean supplier) {
        return erp.post("/partners", with("partnerName", name, "customer", customer, "supplier", supplier)).path("partnerId").asText();
    }

    private String item(String code, String name, String type, String unit, String lots) {
        return erp.post("/items", with("itemCode", code, "itemName", name, "itemType", type, "unitId", unit, "lotManageYn", lots))
            .path("itemId").asText();
    }

    private String open(String item, int quantity, String place) {
        return erp.post("/inventories", with("itemId", item, "quantity", quantity, "location", place)).path("inventoryId").asText();
    }

    JsonNode move(String stock, String type, int quantity) {
        return erp.post("/inventory-transactions", body("inventoryId", stock, "transactionType", type, "quantity", quantity));
    }

    JsonNode purchase(String item, int quantity, int price) {
        JsonNode draft = erp.post("/purchase-orders", with("supplierName", "Mill", "lines",
            List.of(Map.of("itemId", item, "quantity", quantity, "unitPrice", price))));
        return erp.post("/purchase-orders/" + draft.path("purchaseOrderId").asText() + "/order", null);
    }

    JsonNode receive(String order, String line, int quantity, String lot) {
        Map<String, Object> what = new HashMap<>(Map.of("lineId", line, "quantity", quantity, "location", "RM"));
        if (lot != null) {
            what.put("lotNo", lot);
            what.put("expiryDate", today.plusDays(300).toString());
        }
        return erp.post(order + "/receipts", body("lines", List.of(what)));
    }

    private static JsonNode receipt(JsonNode order, String lot) {
        for (JsonNode receipt : order.path("receipts")) {
            if (lot.equals(receipt.path("lotNo").asText())) {
                return receipt;
            }
        }
        throw new IllegalStateException(lot + " in " + order);
    }

    JsonNode bill(String receipt, LocalDate on) {
        return erp.post("/purchase-invoices", with("partnerId", mill, "receiptIds", List.of(receipt), "issueDate", on.toString(), "taxType",
            "taxable"));
    }

    JsonNode order(String partner, LocalDate on, int quantity, int price) {
        JsonNode draft = erp.post("/sales-orders", with("partnerId", partner, "orderDate", on.toString(), "lines",
            List.of(Map.of("itemId", bread, "quantity", quantity, "unitPrice", price))));
        return erp.post("/sales-orders/" + draft.path("salesOrderId").asText() + "/confirm", Map.of("expectedVersion", 0));
    }

    JsonNode ship(JsonNode order, LocalDate on, int quantity) {
        return erp.post("/sales-shipments", body("salesOrderId", order.path("salesOrderId").asText(), "shippedOn", on.toString(), "lines",
            List.of(Map.of("orderLineId", order.path("lines").get(0).path("lineId").asText(), "inventoryId", shelf, "quantity", quantity))));
    }

    JsonNode invoice(String partner, LocalDate on, JsonNode shipment) {
        return erp.post("/sales-invoices", with("partnerId", partner, "shipmentIds", List.of(shipment.path("shipmentId").asText()),
            "issueDate", on.toString(), "taxType", "taxable"));
    }

    private void sell(String partner, LocalDate on, int quantity, int price) {
        ship(order(partner, on, quantity, price), on, quantity);
    }

    /** A body of the project's own document. */
    Map<String, Object> with(Object... pairs) {
        Map<String, Object> made = body(pairs);
        made.put("projectId", project);
        return made;
    }

    /** A body that says which request it is. */
    static Map<String, Object> body(Object... pairs) {
        Map<String, Object> made = new HashMap<>(Map.of("requestId", UUID.randomUUID().toString()));
        for (int at = 0; at < pairs.length; at += 2) {
            made.put((String) pairs[at], pairs[at + 1]);
        }
        return made;
    }

    /** The same company asked through another service. */
    MadeUpCompany at(RunningService other) {
        MadeUpCompany there = new MadeUpCompany(other, project, today);
        there.bakery = bakery;
        there.cafe = cafe;
        there.mill = mill;
        there.flour = flour;
        there.bread = bread;
        there.roll = roll;
        there.shelf = shelf;
        there.flourLot = flourLot;
        there.openOrderLine = openOrderLine;
        there.openPurchase = openPurchase;
        there.openPurchaseLine = openPurchaseLine;
        return there;
    }
}
