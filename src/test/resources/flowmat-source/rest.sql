-- Made-up rows for the tables the company of MadeUpCompany does not reach through the service, so that every table is copied once.
INSERT INTO accounting_profile (project_id, receivable_account, revenue_account, output_vat_account, purchase_account, input_vat_account,
    payable_account, bank_account, cash_account, notes_receivable_account, notes_payable_account, version, updated_by, updated_at)
VALUES ('prj-company', '108', '401', '255', '146', '135', '251', '103', '101', '110', '252', 0, 'demo-owner', now());
INSERT INTO bank_depositor_memory (memory_id, project_id, depositor_key, depositor_name, partner_id, updated_by, updated_at)
SELECT 'dm-1', project_id, '동네빵집', '동네 빵집', partner_id, 'demo-owner', now() FROM partner WHERE partner_name = 'Cafe';
INSERT INTO bank_payee_memory (memory_id, project_id, payee_key, payee_name, partner_id, updated_by, updated_at)
SELECT 'pm-1', project_id, 'mill', 'Mill', partner_id, 'demo-owner', now() FROM partner WHERE partner_name = 'Mill';
INSERT INTO bom_effectivity_change (change_id, bom_id, request_id, period_version, reason, changed_by, changed_at, effective_from)
SELECT 'ec-1', bom_id, gen_random_uuid(), 1, 'New flour', 'demo-owner', now(), current_date FROM bom_header;
INSERT INTO expense_plan (expense_plan_id, project_id, plan_name, category, amount, day_of_month, method, first_month, created_by, created_at)
VALUES ('ep-1', 'prj-company', 'Rent', 'rent', 300000, 31, 'bank_transfer', '2026-01-01', 'demo-owner', now());
INSERT INTO item_cost_history (item_cost_history_id, project_id, item_id, previous_unit_cost, unit_cost, changed_by, changed_at)
SELECT 'ch-1', project_id, item_id, NULL, 812.3456, 'demo-owner', now() FROM item WHERE item_code = 'FLOUR';
INSERT INTO item_disposal_cost (item_id, disposal_cost, updated_by, updated_at)
SELECT item_id, 12.5, 'demo-owner', now() FROM item WHERE item_code = 'FLOUR';
INSERT INTO item_disposal_cost_history (item_disposal_cost_history_id, project_id, item_id, disposal_cost, changed_by, changed_at)
SELECT 'dh-1', project_id, item_id, 12.5, 'demo-owner', now() FROM item WHERE item_code = 'FLOUR';
INSERT INTO item_setup_attributes (item_id, attributes, updated_by, updated_at)
SELECT item_id, '{"색": "흰색\t\"A\"\\"}', 'demo-owner', now() FROM item WHERE item_code = 'FLOUR';
INSERT INTO lot_status_event (lot_status_event_id, lot_id, project_id, action, from_status, to_status, created_by, created_at)
SELECT 'le-1', lot_id, project_id, 'closed', 'available', 'closed', 'demo-owner', now() FROM lot_master WHERE lot_no = 'F-OLD';
INSERT INTO lot_trace (lot_trace_id, project_id, parent_lot_id, child_lot_id, consumed_qty, unit)
SELECT 'lt-1', a.project_id, a.lot_id, b.lot_id, 1, 'kg' FROM lot_master a, lot_master b WHERE a.lot_no = 'F-OLD' AND b.lot_no = 'F-OPEN';
INSERT INTO place_safety_stock (place_safety_stock_id, project_id, item_id, location_id, safety_stock_qty, created_by, created_at)
SELECT 'ps-1', i.project_id, item_id, location_id, 50, 'demo-owner', now() FROM item i JOIN storage_location l USING (project_id)
WHERE item_code = 'FLOUR' AND location_code = 'RM';
INSERT INTO purchase_setting (project_id, approval_limit, updated_by, updated_at) VALUES ('prj-company', 1000000, 'demo-owner', now());
INSERT INTO purchase_approval_step (step_id, project_id, step_no, from_value, approver_id) VALUES ('st-1', 'prj-company', 1, 1000000, 'demo-owner');
INSERT INTO purchase_order_approval (approval_id, purchase_order_id, approver_id, approved_at)
SELECT 'oa-1', purchase_order_id, 'demo-owner', now() FROM purchase_order WHERE project_id = 'prj-company' AND order_number = 'PO-0001';
INSERT INTO purchase_order_date_change (change_id, purchase_order_id, expected_date, reason, changed_by, changed_at)
SELECT 'od-1', purchase_order_id, current_date, 'Late', 'demo-owner', now() FROM purchase_order
WHERE project_id = 'prj-company' AND order_number = 'PO-0001';
INSERT INTO supplier (supplier_id, project_id, lead_time_days, created_by, created_at)
SELECT partner_id, project_id, 7, 'demo-owner', now() FROM partner WHERE partner_name = 'Mill';
INSERT INTO supplier_item (supplier_item_id, project_id, item_id, supplier_id, supplier_item_code, unit_price, updated_by, updated_at)
SELECT 'si-1', i.project_id, item_id, supplier_id, 'M-FLOUR', 800, 'demo-owner', now() FROM item i JOIN supplier USING (project_id)
WHERE item_code = 'FLOUR';
INSERT INTO unbilled_receipt_close (close_id, project_id, receipt_id, seq, action, reason, request_id, acted_by, acted_at)
SELECT 'uc-1', 'prj-company', receipt_id, 1, 'close', 'Free samples', 'uc-1', 'demo-owner', now() FROM purchase_receipt WHERE quantity = 15;
