-- The ERP's tables as FlowMat 90c24629 has them after V1 to V200, written by scripts/extract/baseline.sh.
-- Foreign keys to tables that are not here were left out; their columns stay as values:
--   production_run.work_instruction_id -> work_instruction
--   production_run.workflow_revision_id -> workflow_revision
--   project.organization_id -> organization
--   work_order.equipment_id -> equipment

CREATE TABLE accounting_profile (
    project_id character varying(50) NOT NULL,
    receivable_account character varying(20) NOT NULL,
    revenue_account character varying(20) NOT NULL,
    output_vat_account character varying(20) NOT NULL,
    purchase_account character varying(20) NOT NULL,
    input_vat_account character varying(20) NOT NULL,
    payable_account character varying(20) NOT NULL,
    bank_account character varying(20) NOT NULL,
    cash_account character varying(20) NOT NULL,
    notes_receivable_account character varying(20) NOT NULL,
    notes_payable_account character varying(20) NOT NULL,
    version bigint NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    bad_debt_account character varying(20) DEFAULT '835'::character varying NOT NULL
);

CREATE TABLE bank_depositor_memory (
    memory_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    depositor_key character varying(200) NOT NULL,
    depositor_name character varying(200) NOT NULL,
    partner_id character varying(50) NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL
);

CREATE TABLE bank_payee_memory (
    memory_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payee_key character varying(200) NOT NULL,
    payee_name character varying(200) NOT NULL,
    partner_id character varying(50) NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL
);

CREATE TABLE billing_period_close (
    close_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    seq integer NOT NULL,
    action character varying(10) NOT NULL,
    closed_through date,
    reason character varying(500),
    request_id character varying(100) NOT NULL,
    acted_by character varying(50) NOT NULL,
    acted_at timestamp with time zone NOT NULL,
    CONSTRAINT billing_period_close_action_check CHECK (((action)::text = ANY ((ARRAY['close'::character varying, 'reopen'::character varying])::text[])))
);

CREATE TABLE billing_profile (
    project_id character varying(50) NOT NULL,
    company_name character varying(100) NOT NULL,
    business_number character varying(10) NOT NULL,
    representative character varying(50),
    address character varying(200),
    business_type character varying(50),
    business_item character varying(50),
    email character varying(100),
    version bigint DEFAULT 0 NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    CONSTRAINT billing_profile_business_number_check CHECK (((business_number)::text ~ '^[0-9]{10}$'::text))
);

CREATE TABLE bom_effectivity_change (
    change_id character varying(50) NOT NULL,
    bom_id character varying(50) NOT NULL,
    request_id uuid NOT NULL,
    previous_effective_from date,
    previous_effective_to date,
    effective_from date,
    effective_to date,
    period_version bigint NOT NULL,
    reason character varying(1000) NOT NULL,
    changed_by character varying(50) NOT NULL,
    changed_at timestamp with time zone NOT NULL,
    CONSTRAINT bom_effectivity_change_period_version_check CHECK ((period_version > 0)),
    CONSTRAINT ck_bom_effectivity_range CHECK (((effective_from IS NULL) OR (effective_to IS NULL) OR (effective_to >= effective_from)))
);

CREATE TABLE bom_header (
    bom_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    target_item_id character varying(50) NOT NULL,
    bom_name character varying(100) NOT NULL,
    bom_version integer DEFAULT 1 NOT NULL,
    base_quantity numeric(14,4) DEFAULT 1.0 NOT NULL,
    base_unit character varying(20) DEFAULT 'ea'::character varying NOT NULL,
    output_quantity numeric(14,4) DEFAULT 1.0,
    bom_status character varying(20) DEFAULT 'draft'::character varying,
    approval_status character varying(20) DEFAULT 'draft'::character varying,
    approved_by character varying(50),
    approved_at timestamp with time zone,
    active_yn character(1) DEFAULT 'Y'::bpchar,
    effective_from date,
    effective_to date,
    note text,
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar,
    effective_period_version bigint DEFAULT 0 NOT NULL,
    submitted_by character varying(50),
    submitted_at timestamp with time zone,
    CONSTRAINT bom_header_effective_period_version_check CHECK ((effective_period_version >= 0))
);

CREATE TABLE bom_line (
    bom_line_id character varying(50) NOT NULL,
    bom_id character varying(50) NOT NULL,
    child_item_id character varying(50) NOT NULL,
    line_type character varying(20) DEFAULT 'material'::character varying,
    quantity numeric(14,4) NOT NULL,
    unit character varying(20) NOT NULL,
    scrap_rate numeric(5,4) DEFAULT 0.0,
    optional_yn character(1) DEFAULT 'N'::bpchar,
    substitute_group character varying(50),
    priority integer DEFAULT 0,
    sort_order integer DEFAULT 0,
    note text,
    created_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    phantom_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    CONSTRAINT ck_bom_line_phantom_material CHECK (((phantom_yn = 'N'::bpchar) OR (line_type IS NULL) OR ((line_type)::text = 'material'::text))),
    CONSTRAINT ck_bom_line_phantom_yn CHECK ((phantom_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT ck_bom_line_type CHECK (((line_type)::text = ANY ((ARRAY['material'::character varying, 'by_product'::character varying, 'waste'::character varying])::text[])))
);

CREATE TABLE collection_contact (
    contact_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    partner_id character varying(50) NOT NULL,
    contacted_on date NOT NULL,
    method character varying(20) NOT NULL,
    note character varying(500),
    past_due_amount numeric(18,0) NOT NULL,
    promised_on date,
    promised_amount numeric(18,0),
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_collection_contact_cancel CHECK ((((cancelled_at IS NULL) = (cancelled_by IS NULL)) AND ((cancelled_at IS NULL) = (cancel_reason IS NULL)))),
    CONSTRAINT ck_collection_contact_promise CHECK ((((promised_on IS NULL) AND (promised_amount IS NULL)) OR ((promised_on >= contacted_on) AND (promised_amount > (0)::numeric) AND (promised_amount <= past_due_amount)))),
    CONSTRAINT collection_contact_method_check CHECK (((method)::text = ANY ((ARRAY['phone'::character varying, 'visit'::character varying, 'email'::character varying, 'letter'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT collection_contact_past_due_amount_check CHECK ((past_due_amount >= (0)::numeric))
);

CREATE TABLE company_expense (
    expense_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    expense_number character varying(20) NOT NULL,
    request_id character varying(100) NOT NULL,
    status character varying(20) NOT NULL,
    spent_on date NOT NULL,
    category character varying(20) NOT NULL,
    amount numeric(18,0) NOT NULL,
    method character varying(20) NOT NULL,
    payee character varying(100),
    note character varying(500),
    expense_plan_id character varying(50),
    plan_month date,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_company_expense_cancelled CHECK ((((status)::text = 'cancelled'::text) = ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT ck_company_expense_plan CHECK (((expense_plan_id IS NULL) = (plan_month IS NULL))),
    CONSTRAINT company_expense_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT company_expense_category_check CHECK (((category)::text = ANY ((ARRAY['payroll'::character varying, 'insurance'::character varying, 'rent'::character varying, 'utilities'::character varying, 'telecom'::character varying, 'vehicle'::character varying, 'supplies'::character varying, 'meals'::character varying, 'tax'::character varying, 'fees'::character varying, 'interest'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT company_expense_method_check CHECK (((method)::text = ANY ((ARRAY['bank_transfer'::character varying, 'cash'::character varying, 'card'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT company_expense_status_check CHECK (((status)::text = ANY ((ARRAY['recorded'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE credited_return (
    return_id character varying(50) NOT NULL,
    credit_note_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL
);

CREATE TABLE customer_item_code (
    code_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    partner_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    customer_item_code character varying(50) NOT NULL,
    customer_item_name character varying(100),
    version bigint DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    CONSTRAINT customer_item_code_customer_item_code_check CHECK ((btrim((customer_item_code)::text) <> ''::text))
);

CREATE TABLE customer_payment (
    payment_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    received_on date NOT NULL,
    amount numeric(18,0) NOT NULL,
    method character varying(20) NOT NULL,
    reference character varying(100),
    note character varying(500),
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_customer_payment_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT customer_payment_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT customer_payment_method_check CHECK (((method)::text = ANY ((ARRAY['bank_transfer'::character varying, 'cash'::character varying, 'card'::character varying, 'bill'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT customer_payment_status_check CHECK (((status)::text = ANY ((ARRAY['recorded'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE customer_refund (
    refund_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_id character varying(50) NOT NULL,
    refund_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    refunded_on date NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    amount numeric(18,0) NOT NULL,
    method character varying(20) NOT NULL,
    reason character varying(500) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_customer_refund_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT customer_refund_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT customer_refund_method_check CHECK (((method)::text = ANY ((ARRAY['bank_transfer'::character varying, 'cash'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT customer_refund_status_check CHECK (((status)::text = ANY ((ARRAY['issued'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE expense_plan (
    expense_plan_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    plan_name character varying(100) NOT NULL,
    category character varying(20) NOT NULL,
    amount numeric(18,0) NOT NULL,
    day_of_month integer NOT NULL,
    method character varying(20) NOT NULL,
    payee character varying(100),
    first_month date NOT NULL,
    last_month date,
    version bigint DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    CONSTRAINT expense_plan_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT expense_plan_category_check CHECK (((category)::text = ANY ((ARRAY['payroll'::character varying, 'insurance'::character varying, 'rent'::character varying, 'utilities'::character varying, 'telecom'::character varying, 'vehicle'::character varying, 'supplies'::character varying, 'meals'::character varying, 'tax'::character varying, 'fees'::character varying, 'interest'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT expense_plan_check CHECK (((last_month IS NULL) OR ((EXTRACT(day FROM last_month) = (1)::numeric) AND (last_month >= first_month)))),
    CONSTRAINT expense_plan_day_of_month_check CHECK (((day_of_month >= 1) AND (day_of_month <= 31))),
    CONSTRAINT expense_plan_first_month_check CHECK ((EXTRACT(day FROM first_month) = (1)::numeric)),
    CONSTRAINT expense_plan_method_check CHECK (((method)::text = ANY ((ARRAY['bank_transfer'::character varying, 'cash'::character varying, 'card'::character varying, 'other'::character varying])::text[])))
);

CREATE TABLE flow_rule (
    rule_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    target_type character varying(50) NOT NULL,
    target_id character varying(50) NOT NULL,
    rule_name character varying(100) NOT NULL,
    rule_desc text,
    condition_type character varying(30) DEFAULT 'expression'::character varying NOT NULL,
    condition_expression text NOT NULL,
    action_type character varying(30) DEFAULT 'validate'::character varying NOT NULL,
    action_config jsonb DEFAULT '{}'::jsonb NOT NULL,
    priority integer DEFAULT 0,
    enabled_yn character(1) DEFAULT 'Y'::bpchar,
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar
);

CREATE TABLE inspection_standard (
    standard_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    inspection_type character varying(50) NOT NULL,
    stage character varying(20) DEFAULT 'production'::character varying NOT NULL,
    standard_min numeric(14,4),
    standard_max numeric(14,4),
    unit character varying(20),
    required_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    active_yn character(1) DEFAULT 'Y'::bpchar NOT NULL,
    note character varying(500),
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    CONSTRAINT ck_inspection_standard_active CHECK ((active_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT ck_inspection_standard_deleted CHECK ((deleted_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT ck_inspection_standard_limits CHECK (((standard_min IS NULL) OR (standard_max IS NULL) OR (standard_min <= standard_max))),
    CONSTRAINT ck_inspection_standard_required CHECK ((required_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT ck_inspection_standard_stage CHECK (((stage)::text = ANY ((ARRAY['receipt'::character varying, 'production'::character varying, 'any'::character varying])::text[])))
);

CREATE TABLE integration_job (
    job_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    name character varying(100) NOT NULL,
    kind character varying(20) NOT NULL,
    profile_version_id character varying(50) NOT NULL,
    operation_id character varying(100) NOT NULL,
    verify_operation_id character varying(100),
    mapping_json jsonb NOT NULL,
    note character varying(200),
    schedule_cron character varying(100),
    schedule_enabled boolean DEFAULT false NOT NULL,
    next_run_at timestamp with time zone,
    run_as character varying(50),
    failures_in_row integer DEFAULT 0 NOT NULL,
    paused_reason character varying(300),
    version integer DEFAULT 1 NOT NULL,
    deleted_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_integration_job_schedule CHECK (((NOT schedule_enabled) OR ((schedule_cron IS NOT NULL) AND (run_as IS NOT NULL)))),
    CONSTRAINT integration_job_failures_in_row_check CHECK ((failures_in_row >= 0)),
    CONSTRAINT integration_job_kind_check CHECK (((kind)::text = ANY ((ARRAY['pull_items'::character varying, 'pull_stock'::character varying, 'push_stock'::character varying])::text[]))),
    CONSTRAINT integration_job_name_check CHECK ((length(btrim((name)::text)) > 0))
);

CREATE TABLE inventory (
    inventory_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    lot_id character varying(50),
    quantity numeric(14,4) DEFAULT 0.0 NOT NULL,
    reserved_quantity numeric(14,4) DEFAULT 0.0,
    available_quantity numeric(14,4) DEFAULT 0.0,
    inbound_expected_qty numeric(14,4) DEFAULT 0.0,
    outbound_expected_qty numeric(14,4) DEFAULT 0.0,
    min_threshold numeric(14,4) DEFAULT 0.0,
    max_threshold numeric(14,4),
    inventory_status character varying(20) DEFAULT 'available'::character varying,
    location character varying(100),
    warehouse_code character varying(50),
    zone character varying(50),
    lot_no character varying(100),
    expiry_date date,
    locked_yn character(1) DEFAULT 'N'::bpchar,
    last_checked_at timestamp with time zone,
    last_checked_by character varying(50),
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE inventory_count_plan (
    plan_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    request_id uuid NOT NULL,
    blind boolean NOT NULL,
    status character varying(30) DEFAULT 'open'::character varying NOT NULL,
    note character varying(500),
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    submitted_by character varying(50),
    submitted_at timestamp with time zone,
    count_id character varying(50),
    assigned_to character varying(50),
    CONSTRAINT inventory_count_plan_status_check CHECK (((status)::text = ANY ((ARRAY['open'::character varying, 'recount_required'::character varying, 'submitted'::character varying])::text[])))
);

CREATE TABLE inventory_count_plan_line (
    line_id character varying(50) NOT NULL,
    plan_id character varying(50) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    lot_id character varying(50),
    location character varying(100),
    baseline_quantity numeric(14,4) NOT NULL,
    baseline_version bigint NOT NULL,
    checkpoint_quantity numeric(14,4) NOT NULL,
    checkpoint_version bigint NOT NULL,
    counted_quantity numeric(14,4),
    requires_recount boolean DEFAULT false NOT NULL,
    counted_by character varying(50),
    counted_at timestamp with time zone,
    entry_version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT inventory_count_plan_line_baseline_quantity_check CHECK ((baseline_quantity >= (0)::numeric)),
    CONSTRAINT inventory_count_plan_line_checkpoint_quantity_check CHECK ((checkpoint_quantity >= (0)::numeric)),
    CONSTRAINT inventory_count_plan_line_counted_quantity_check CHECK ((counted_quantity >= (0)::numeric))
);

CREATE TABLE inventory_setting (
    project_id character varying(50) NOT NULL,
    storage_condition_policy character varying(10) DEFAULT 'warn'::character varying NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    CONSTRAINT inventory_setting_storage_condition_policy_check CHECK (((storage_condition_policy)::text = ANY ((ARRAY['warn'::character varying, 'refuse'::character varying])::text[])))
);

CREATE TABLE inventory_transaction (
    inventory_transaction_id character varying(50) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    lot_id character varying(50),
    transaction_type character varying(30) NOT NULL,
    quantity_delta numeric(14,4) NOT NULL,
    reserved_delta numeric(14,4) DEFAULT 0.0,
    available_delta numeric(14,4) DEFAULT 0.0,
    quantity_after numeric(14,4),
    reserved_after numeric(14,4),
    available_after numeric(14,4),
    reference_type character varying(30),
    reference_id character varying(50),
    note text,
    created_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    request_id character varying(100)
);

CREATE TABLE invoiced_receipt (
    receipt_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL
);

CREATE TABLE invoiced_shipment (
    shipment_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL
);

CREATE TABLE item (
    item_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_code character varying(50) NOT NULL,
    item_name character varying(100) NOT NULL,
    item_type character varying(50),
    item_category character varying(50),
    resource_category character varying(30) DEFAULT 'material'::character varying NOT NULL,
    resource_type character varying(50),
    domain_resource_type_id character varying(50),
    item_group character varying(50),
    item_status character varying(20) DEFAULT 'active'::character varying,
    unit character varying(20),
    unit_id character varying(50),
    purchase_unit character varying(20),
    production_unit character varying(20),
    conversion_rate numeric(18,8) DEFAULT 1.0,
    unit_cost numeric(14,4) DEFAULT 0.0,
    cost_calc_type character varying(30) DEFAULT 'per_quantity'::character varying,
    spec character varying(200),
    spec_json jsonb DEFAULT '{}'::jsonb,
    barcode character varying(100),
    sku character varying(100),
    item_desc text,
    stock_managed_yn character(1) DEFAULT 'Y'::bpchar,
    metered_yn character(1) DEFAULT 'N'::bpchar,
    consumable_yn character(1) DEFAULT 'Y'::bpchar,
    reusable_yn character(1) DEFAULT 'N'::bpchar,
    physical_yn character(1) DEFAULT 'Y'::bpchar,
    digital_yn character(1) DEFAULT 'N'::bpchar,
    stateful_yn character(1) DEFAULT 'Y'::bpchar,
    safety_stock_qty numeric(14,4) DEFAULT 0.0,
    lead_time_days integer,
    storage_condition character varying(100),
    expiry_manage_yn character(1) DEFAULT 'N'::bpchar,
    lot_manage_yn character(1) DEFAULT 'N'::bpchar,
    serial_manage_yn character(1) DEFAULT 'N'::bpchar,
    allergen_info jsonb DEFAULT '{}'::jsonb,
    hazard_info jsonb DEFAULT '{}'::jsonb,
    metadata jsonb DEFAULT '{}'::jsonb,
    active_yn character(1) DEFAULT 'Y'::bpchar,
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar,
    lot_release_required_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    CONSTRAINT ck_item_lot_release_required_yn CHECK ((lot_release_required_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar])))
);

CREATE TABLE item_cost_history (
    item_cost_history_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    previous_unit_cost numeric(14,4),
    unit_cost numeric(14,4),
    changed_by character varying(50) NOT NULL,
    changed_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_item_cost_history_costs CHECK ((((previous_unit_cost IS NULL) OR (previous_unit_cost >= (0)::numeric)) AND ((unit_cost IS NULL) OR (unit_cost >= (0)::numeric))))
);

CREATE TABLE item_disposal_cost (
    item_id character varying(50) NOT NULL,
    disposal_cost numeric(14,4),
    version bigint DEFAULT 0 NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    CONSTRAINT item_disposal_cost_disposal_cost_check CHECK (((disposal_cost IS NULL) OR (disposal_cost >= (0)::numeric))),
    CONSTRAINT item_disposal_cost_version_check CHECK ((version >= 0))
);

CREATE TABLE item_disposal_cost_history (
    item_disposal_cost_history_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    previous_disposal_cost numeric(14,4),
    disposal_cost numeric(14,4),
    changed_by character varying(50) NOT NULL,
    changed_at timestamp with time zone NOT NULL,
    CONSTRAINT item_disposal_cost_history_disposal_cost_check CHECK (((disposal_cost IS NULL) OR (disposal_cost >= (0)::numeric))),
    CONSTRAINT item_disposal_cost_history_previous_disposal_cost_check CHECK (((previous_disposal_cost IS NULL) OR (previous_disposal_cost >= (0)::numeric)))
);

CREATE TABLE item_setup_attributes (
    item_id character varying(50) NOT NULL,
    attributes jsonb DEFAULT '{}'::jsonb NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_item_setup_attributes_object CHECK ((jsonb_typeof(attributes) = 'object'::text)),
    CONSTRAINT ck_item_setup_attributes_strings CHECK ((NOT jsonb_path_exists(attributes, '$.*?(@.type() != "string")'::jsonpath))),
    CONSTRAINT item_setup_attributes_version_check CHECK ((version >= 0))
);

CREATE TABLE lot_master (
    lot_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    inventory_id character varying(50),
    production_run_id character varying(50),
    lot_no character varying(100) NOT NULL,
    serial_no character varying(100),
    produced_at timestamp with time zone,
    received_at timestamp with time zone,
    expiry_date date,
    lot_status character varying(20) DEFAULT 'available'::character varying,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE lot_status_event (
    lot_status_event_id character varying(50) NOT NULL,
    lot_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    action character varying(20) NOT NULL,
    from_status character varying(20),
    to_status character varying(20) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    CONSTRAINT lot_status_event_action_check CHECK (((action)::text = ANY ((ARRAY['closed'::character varying, 'reopened'::character varying])::text[])))
);

CREATE TABLE lot_trace (
    lot_trace_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    parent_lot_id character varying(50) NOT NULL,
    child_lot_id character varying(50) NOT NULL,
    production_run_id character varying(50),
    process_id character varying(50),
    consumed_qty numeric(14,4),
    produced_qty numeric(14,4),
    unit character varying(20),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE nonconformity (
    nonconformity_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    ncr_no character varying(20) NOT NULL,
    title character varying(200) NOT NULL,
    description character varying(2000),
    severity character varying(20) NOT NULL,
    status character varying(20) DEFAULT 'open'::character varying NOT NULL,
    item_id character varying(50),
    lot_id character varying(50),
    production_run_id character varying(50),
    root_cause character varying(2000),
    disposition character varying(30) DEFAULT 'pending'::character varying NOT NULL,
    raised_by character varying(50) NOT NULL,
    raised_at timestamp with time zone NOT NULL,
    closed_by character varying(50),
    closed_at timestamp with time zone,
    closure_note character varying(1000),
    verification_result character varying(20),
    verification_note character varying(1000),
    verified_by character varying(50),
    verified_at timestamp with time zone,
    verification_due_date date,
    CONSTRAINT ck_nonconformity_closed CHECK ((((status)::text = 'open'::text) = (closed_at IS NULL))),
    CONSTRAINT ck_nonconformity_disposition CHECK (((disposition)::text = ANY ((ARRAY['pending'::character varying, 'use_as_is'::character varying, 'rework'::character varying, 'scrap'::character varying, 'return_to_supplier'::character varying])::text[]))),
    CONSTRAINT ck_nonconformity_severity CHECK (((severity)::text = ANY ((ARRAY['minor'::character varying, 'major'::character varying, 'critical'::character varying])::text[]))),
    CONSTRAINT ck_nonconformity_status CHECK (((status)::text = ANY ((ARRAY['open'::character varying, 'closed'::character varying, 'cancelled'::character varying])::text[]))),
    CONSTRAINT ck_nonconformity_verification CHECK ((((verification_result IS NULL) AND (verified_by IS NULL) AND (verified_at IS NULL)) OR (((verification_result)::text = ANY ((ARRAY['effective'::character varying, 'not_effective'::character varying])::text[])) AND (verified_by IS NOT NULL) AND (verified_at IS NOT NULL) AND ((status)::text = 'closed'::text)))),
    CONSTRAINT ck_nonconformity_verification_due CHECK (((verification_due_date IS NULL) OR ((status)::text = 'closed'::text)))
);

CREATE TABLE opportunity (
    opportunity_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    opportunity_number character varying(20) NOT NULL,
    partner_id character varying(50) NOT NULL,
    title character varying(100) NOT NULL,
    stage character varying(20) NOT NULL,
    expected_amount numeric(18,0),
    expected_close_on date,
    owner_id character varying(50),
    lost_reason character varying(500),
    sales_order_id character varying(50),
    note character varying(500),
    version bigint NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    probability integer,
    CONSTRAINT ck_opportunity_lost CHECK ((((stage)::text <> 'lost'::text) OR (lost_reason IS NOT NULL))),
    CONSTRAINT opportunity_expected_amount_check CHECK (((expected_amount IS NULL) OR (expected_amount >= (0)::numeric))),
    CONSTRAINT opportunity_probability_check CHECK (((probability IS NULL) OR ((probability >= 0) AND (probability <= 100)))),
    CONSTRAINT opportunity_stage_check CHECK (((stage)::text = ANY ((ARRAY['lead'::character varying, 'qualified'::character varying, 'proposal'::character varying, 'won'::character varying, 'lost'::character varying])::text[])))
);

CREATE TABLE outbox_delivery (
    event_id uuid NOT NULL,
    consumer character varying(100) NOT NULL,
    delivered_at timestamp with time zone NOT NULL
);

CREATE TABLE outbox_event (
    event_id uuid NOT NULL,
    event_type character varying(120) NOT NULL,
    schema_version integer NOT NULL,
    source character varying(60) NOT NULL,
    organization_id character varying(36),
    project_id character varying(36),
    aggregate_id character varying(64) NOT NULL,
    aggregate_version bigint NOT NULL,
    correlation_id character varying(100) NOT NULL,
    causation_id character varying(100),
    occurred_at timestamp with time zone NOT NULL,
    payload jsonb NOT NULL,
    status character varying(20) DEFAULT 'pending'::character varying NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    next_attempt_at timestamp with time zone NOT NULL,
    last_error character varying(1000),
    delivered_at timestamp with time zone,
    CONSTRAINT outbox_event_attempts_check CHECK ((attempts >= 0)),
    CONSTRAINT outbox_event_schema_version_check CHECK ((schema_version >= 1)),
    CONSTRAINT outbox_event_status_check CHECK (((status)::text = ANY ((ARRAY['pending'::character varying, 'delivered'::character varying, 'failed'::character varying])::text[])))
);

CREATE TABLE partner (
    partner_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    partner_code character varying(30),
    partner_name character varying(100) NOT NULL,
    customer_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    supplier_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    business_number character varying(10),
    representative character varying(50),
    contact_name character varying(50),
    phone character varying(30),
    email character varying(100),
    address character varying(200),
    payment_terms_days integer,
    note character varying(500),
    active_yn character(1) DEFAULT 'Y'::bpchar NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    credit_limit numeric(15,0),
    CONSTRAINT ck_partner_credit_limit CHECK (((credit_limit IS NULL) OR (credit_limit >= (0)::numeric))),
    CONSTRAINT ck_partner_role CHECK (((customer_yn = 'Y'::bpchar) OR (supplier_yn = 'Y'::bpchar))),
    CONSTRAINT partner_active_yn_check CHECK ((active_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT partner_business_number_check CHECK (((business_number IS NULL) OR ((business_number)::text ~ '^[0-9]{10}$'::text))),
    CONSTRAINT partner_customer_yn_check CHECK ((customer_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT partner_payment_terms_days_check CHECK (((payment_terms_days IS NULL) OR ((payment_terms_days >= 0) AND (payment_terms_days <= 365)))),
    CONSTRAINT partner_supplier_yn_check CHECK ((supplier_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar])))
);

CREATE TABLE payment_allocation (
    allocation_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    amount numeric(18,0) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    released_at timestamp with time zone,
    CONSTRAINT payment_allocation_amount_check CHECK ((amount > (0)::numeric))
);

CREATE TABLE payment_release (
    release_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    amount numeric(18,0) NOT NULL,
    request_id character varying(100) NOT NULL,
    credit_note_id character varying(50),
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    CONSTRAINT payment_release_amount_check CHECK ((amount > (0)::numeric))
);

CREATE TABLE place_safety_stock (
    place_safety_stock_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    location_id character varying(50) NOT NULL,
    safety_stock_qty numeric(14,4) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    CONSTRAINT ck_place_safety_stock_qty CHECK ((safety_stock_qty > (0)::numeric))
);

CREATE TABLE production_run (
    production_run_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    workflow_id character varying(50),
    work_order_id character varying(50),
    bom_id character varying(50),
    bom_version integer,
    run_number character varying(30) NOT NULL,
    run_type character varying(20) DEFAULT 'actual'::character varying,
    run_status character varying(20) DEFAULT 'pending'::character varying,
    target_item_id character varying(50),
    planned_output_qty numeric(14,4) NOT NULL,
    actual_output_qty numeric(14,4),
    good_qty numeric(14,4),
    defect_qty numeric(14,4),
    yield_rate numeric(5,4),
    planned_start_at timestamp with time zone,
    planned_end_at timestamp with time zone,
    actual_start_at timestamp with time zone,
    actual_end_at timestamp with time zone,
    planned_duration_min integer,
    simulation_config jsonb DEFAULT '{}'::jsonb,
    simulation_result jsonb DEFAULT '{}'::jsonb,
    bottleneck_process_id character varying(50),
    total_material_cost numeric(16,4),
    total_energy_cost numeric(16,4),
    total_labor_cost numeric(16,4),
    total_cost numeric(16,4),
    cost_per_unit numeric(16,4),
    note text,
    started_by character varying(50),
    finished_by character varying(50),
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar,
    bom_base_quantity numeric(14,4),
    workflow_revision_id character varying(50),
    work_instruction_id character varying(50)
);

CREATE TABLE project (
    project_id character varying(50) NOT NULL,
    project_name character varying(100) NOT NULL,
    owner_id character varying(50) NOT NULL,
    project_desc text,
    project_status character varying(20) DEFAULT 'active'::character varying NOT NULL,
    project_type character varying(30) DEFAULT 'production'::character varying,
    industry_type character varying(50),
    visibility character varying(20) DEFAULT 'private'::character varying NOT NULL,
    thumbnail_url character varying(255),
    canvas_zoom numeric(6,2) DEFAULT 100.0,
    canvas_offset_x numeric(10,2) DEFAULT 0.0,
    canvas_offset_y numeric(10,2) DEFAULT 0.0,
    canvas_width numeric(10,2) DEFAULT 5000.0,
    canvas_height numeric(10,2) DEFAULT 3000.0,
    grid_size numeric(8,2) DEFAULT 20.0,
    snap_enabled character(1) DEFAULT 'Y'::bpchar,
    project_version integer DEFAULT 1,
    current_workflow_id character varying(50),
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    last_saved_at timestamp with time zone,
    archived_at timestamp with time zone,
    deleted_yn character(1) DEFAULT 'N'::bpchar,
    deleted_at timestamp with time zone,
    time_zone character varying(100) DEFAULT 'Asia/Seoul'::character varying NOT NULL,
    time_zone_version bigint DEFAULT 0 NOT NULL,
    time_zone_updated_by character varying(50),
    organization_id character varying(50),
    CONSTRAINT project_time_zone_version_check CHECK ((time_zone_version >= 0))
);

CREATE TABLE project_edition (
    project_id character varying(50) NOT NULL,
    erp_enabled boolean NOT NULL,
    mes_enabled boolean NOT NULL,
    flow_enabled boolean NOT NULL,
    version bigint NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_project_edition_mes_needs_flow CHECK (((NOT mes_enabled) OR flow_enabled)),
    CONSTRAINT ck_project_edition_some CHECK ((erp_enabled OR mes_enabled OR flow_enabled))
);

CREATE TABLE project_product_move (
    project_id character varying(50) NOT NULL,
    product character varying(10) NOT NULL,
    moved_at timestamp with time zone NOT NULL,
    moved_by character varying(100) NOT NULL,
    returned_at timestamp with time zone,
    returned_by character varying(100),
    CONSTRAINT ck_project_product_move_returned CHECK (((returned_at IS NULL) = (returned_by IS NULL))),
    CONSTRAINT project_product_move_moved_by_check CHECK ((btrim((moved_by)::text) <> ''::text)),
    CONSTRAINT project_product_move_product_check CHECK (((product)::text = ANY ((ARRAY['erp'::character varying, 'mes'::character varying, 'crm'::character varying])::text[])))
);

CREATE TABLE purchase_approval_step (
    step_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    step_no integer NOT NULL,
    from_value numeric(14,4) NOT NULL,
    approver_id character varying(50) NOT NULL,
    CONSTRAINT purchase_approval_step_from_value_check CHECK ((from_value >= (0)::numeric)),
    CONSTRAINT purchase_approval_step_step_no_check CHECK (((step_no >= 1) AND (step_no <= 5)))
);

CREATE TABLE purchase_cost (
    cost_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    cost_number character varying(20) NOT NULL,
    request_id character varying(100) NOT NULL,
    kind character varying(20) NOT NULL,
    vendor_name character varying(100) NOT NULL,
    incurred_on date NOT NULL,
    amount numeric(15,0) NOT NULL,
    basis character varying(20) NOT NULL,
    note character varying(500),
    status character varying(20) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_purchase_cost_cancelled CHECK ((((status)::text = 'cancelled'::text) = ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT purchase_cost_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT purchase_cost_basis_check CHECK (((basis)::text = ANY ((ARRAY['value'::character varying, 'quantity'::character varying])::text[]))),
    CONSTRAINT purchase_cost_kind_check CHECK (((kind)::text = ANY ((ARRAY['freight'::character varying, 'duty'::character varying, 'customs'::character varying, 'insurance'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT purchase_cost_status_check CHECK (((status)::text = ANY ((ARRAY['recorded'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE purchase_cost_share (
    share_id character varying(50) NOT NULL,
    cost_id character varying(50) NOT NULL,
    receipt_id character varying(50) NOT NULL,
    amount numeric(15,0) NOT NULL,
    CONSTRAINT purchase_cost_share_amount_check CHECK ((amount >= (0)::numeric))
);

CREATE TABLE purchase_credit (
    return_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    amount numeric(24,4) NOT NULL,
    credit_note character varying(100),
    credited_by character varying(50) NOT NULL,
    credited_at timestamp with time zone NOT NULL,
    CONSTRAINT purchase_credit_amount_check CHECK ((amount >= (0)::numeric))
);

CREATE TABLE purchase_credit_change (
    change_id character varying(50) NOT NULL,
    return_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    amount numeric(24,4),
    credit_note character varying(100),
    reason character varying(500) NOT NULL,
    changed_by character varying(50) NOT NULL,
    changed_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_purchase_credit_change_note CHECK (((amount IS NOT NULL) OR (credit_note IS NULL))),
    CONSTRAINT purchase_credit_change_amount_check CHECK (((amount IS NULL) OR (amount >= (0)::numeric)))
);

CREATE TABLE purchase_credit_note (
    credit_note_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    credit_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    issue_date date NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    supplier_credit_number character varying(50),
    supply_amount numeric(18,0) NOT NULL,
    tax_amount numeric(18,0) NOT NULL,
    total_amount numeric(18,0) NOT NULL,
    reason character varying(500) NOT NULL,
    frees_receipts boolean NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_purchase_credit_note_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT purchase_credit_note_check CHECK ((total_amount = (supply_amount + tax_amount))),
    CONSTRAINT purchase_credit_note_status_check CHECK (((status)::text = ANY ((ARRAY['recorded'::character varying, 'cancelled'::character varying])::text[]))),
    CONSTRAINT purchase_credit_note_supply_amount_check CHECK ((supply_amount > (0)::numeric)),
    CONSTRAINT purchase_credit_note_tax_amount_check CHECK ((tax_amount >= (0)::numeric))
);

CREATE TABLE purchase_credit_note_credit (
    credit_note_id character varying(50) NOT NULL,
    return_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    amount numeric(18,0) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    released_at timestamp with time zone,
    CONSTRAINT purchase_credit_note_credit_amount_check CHECK ((amount > (0)::numeric))
);

CREATE TABLE purchase_credit_note_line (
    line_id character varying(50) NOT NULL,
    credit_note_id character varying(50) NOT NULL,
    invoice_line_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    supply_amount numeric(18,0) NOT NULL,
    CONSTRAINT purchase_credit_note_line_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT purchase_credit_note_line_supply_amount_check CHECK ((supply_amount > (0)::numeric))
);

CREATE TABLE purchase_invoice (
    invoice_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    invoice_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    tax_type character varying(20) NOT NULL,
    issue_date date NOT NULL,
    due_date date NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    partner_business_number character varying(10),
    supplier_invoice_number character varying(50),
    supply_amount numeric(18,0) NOT NULL,
    tax_amount numeric(18,0) NOT NULL,
    total_amount numeric(18,0) NOT NULL,
    note character varying(500),
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_purchase_invoice_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT purchase_invoice_check CHECK ((due_date >= issue_date)),
    CONSTRAINT purchase_invoice_check1 CHECK ((total_amount = (supply_amount + tax_amount))),
    CONSTRAINT purchase_invoice_status_check CHECK (((status)::text = ANY ((ARRAY['recorded'::character varying, 'cancelled'::character varying])::text[]))),
    CONSTRAINT purchase_invoice_supply_amount_check CHECK ((supply_amount >= (0)::numeric)),
    CONSTRAINT purchase_invoice_tax_amount_check CHECK ((tax_amount >= (0)::numeric)),
    CONSTRAINT purchase_invoice_tax_type_check CHECK (((tax_type)::text = ANY ((ARRAY['taxable'::character varying, 'zero_rated'::character varying, 'exempt'::character varying])::text[])))
);

CREATE TABLE purchase_invoice_line (
    line_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    receipt_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    order_number character varying(30) NOT NULL,
    item_id character varying(50) NOT NULL,
    item_code character varying(50) NOT NULL,
    item_name character varying(100) NOT NULL,
    unit_code character varying(30),
    quantity numeric(14,4) NOT NULL,
    unit_price numeric(14,4) NOT NULL,
    supply_amount numeric(18,0) NOT NULL,
    CONSTRAINT purchase_invoice_line_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT purchase_invoice_line_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT purchase_invoice_line_supply_amount_check CHECK ((supply_amount >= (0)::numeric)),
    CONSTRAINT purchase_invoice_line_unit_price_check CHECK ((unit_price >= (0)::numeric))
);

CREATE TABLE purchase_order (
    purchase_order_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    order_number character varying(20) NOT NULL,
    supplier_name character varying(100) NOT NULL,
    status character varying(20) NOT NULL,
    expected_date date,
    note character varying(500),
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    ordered_by character varying(50),
    ordered_at timestamp with time zone,
    ended_by character varying(50),
    ended_at timestamp with time zone,
    end_reason character varying(500),
    approved_by character varying(50),
    approved_at timestamp with time zone,
    deliver_to character varying(100),
    supplier_id character varying(50),
    CONSTRAINT ck_purchase_order_end CHECK ((((status)::text <> ALL ((ARRAY['closed'::character varying, 'cancelled'::character varying])::text[])) OR ((ended_by IS NOT NULL) AND (end_reason IS NOT NULL)))),
    CONSTRAINT purchase_order_status_check CHECK (((status)::text = ANY ((ARRAY['draft'::character varying, 'ordered'::character varying, 'received'::character varying, 'closed'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE purchase_order_approval (
    approval_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    approver_id character varying(50) NOT NULL,
    approved_at timestamp with time zone NOT NULL
);

CREATE TABLE purchase_order_date_change (
    change_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    line_id character varying(50),
    previous_date date,
    expected_date date,
    reason character varying(500) NOT NULL,
    changed_by character varying(50) NOT NULL,
    changed_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_purchase_order_date_change CHECK ((previous_date IS DISTINCT FROM expected_date))
);

CREATE TABLE purchase_order_line (
    line_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    item_id character varying(50) NOT NULL,
    quantity numeric(14,4) NOT NULL,
    received_quantity numeric(14,4) DEFAULT 0 NOT NULL,
    expected_date date,
    note character varying(500),
    unit_price numeric(14,4),
    supplier_item_code character varying(100),
    replacement_quantity numeric(14,4) DEFAULT 0 NOT NULL,
    CONSTRAINT ck_purchase_order_line_received CHECK (((received_quantity >= (0)::numeric) AND (replacement_quantity >= (0)::numeric) AND (replacement_quantity <= received_quantity) AND (received_quantity <= (quantity + replacement_quantity)))),
    CONSTRAINT purchase_order_line_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT purchase_order_line_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT purchase_order_line_unit_price_check CHECK (((unit_price IS NULL) OR (unit_price >= (0)::numeric)))
);

CREATE TABLE purchase_receipt (
    receipt_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    line_id character varying(50) NOT NULL,
    request_id uuid NOT NULL,
    quantity numeric(14,4) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    location character varying(100),
    lot_no character varying(100),
    received_by character varying(50) NOT NULL,
    received_at timestamp with time zone NOT NULL,
    CONSTRAINT purchase_receipt_quantity_check CHECK ((quantity > (0)::numeric))
);

CREATE TABLE purchase_return (
    return_id character varying(50) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    line_id character varying(50) NOT NULL,
    request_id uuid NOT NULL,
    quantity numeric(14,4) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    location character varying(100),
    lot_no character varying(100),
    reason character varying(500) NOT NULL,
    returned_by character varying(50) NOT NULL,
    returned_at timestamp with time zone NOT NULL,
    nonconformity_id character varying(50),
    ncr_no character varying(20),
    replacement_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    CONSTRAINT ck_purchase_return_ncr CHECK (((nonconformity_id IS NULL) = (ncr_no IS NULL))),
    CONSTRAINT purchase_return_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT purchase_return_replacement_yn_check CHECK ((replacement_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar])))
);

CREATE TABLE purchase_setting (
    project_id character varying(50) NOT NULL,
    approval_limit numeric(14,4),
    version bigint DEFAULT 0 NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    CONSTRAINT purchase_setting_approval_limit_check CHECK (((approval_limit IS NULL) OR (approval_limit >= (0)::numeric)))
);

CREATE TABLE quality_inspection (
    inspection_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    production_run_id character varying(50),
    process_id character varying(50),
    item_id character varying(50),
    lot_id character varying(50),
    inspection_type character varying(50),
    result_status character varying(20) DEFAULT 'pending'::character varying,
    measured_value numeric(14,4),
    standard_min numeric(14,4),
    standard_max numeric(14,4),
    unit character varying(20),
    note text,
    inspected_by character varying(50),
    inspected_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    standard_id character varying(50)
);

CREATE TABLE sales_credit_note (
    credit_note_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    credit_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    issue_date date NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    supply_amount numeric(18,0) NOT NULL,
    tax_amount numeric(18,0) NOT NULL,
    total_amount numeric(18,0) NOT NULL,
    reason character varying(500) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_sales_credit_note_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT sales_credit_note_check CHECK (((total_amount > (0)::numeric) AND (total_amount = (supply_amount + tax_amount)))),
    CONSTRAINT sales_credit_note_status_check CHECK (((status)::text = ANY ((ARRAY['issued'::character varying, 'cancelled'::character varying])::text[]))),
    CONSTRAINT sales_credit_note_supply_amount_check CHECK ((supply_amount >= (0)::numeric)),
    CONSTRAINT sales_credit_note_tax_amount_check CHECK ((tax_amount >= (0)::numeric))
);

CREATE TABLE sales_credit_note_allowance (
    line_id character varying(50) NOT NULL,
    credit_note_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    invoice_line_id character varying(50) NOT NULL,
    shipment_line_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    item_code character varying(50) NOT NULL,
    item_name character varying(100) NOT NULL,
    unit_code character varying(30),
    supply_amount numeric(18,0) NOT NULL,
    CONSTRAINT sales_credit_note_allowance_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT sales_credit_note_allowance_supply_amount_check CHECK ((supply_amount > (0)::numeric))
);

CREATE TABLE sales_credit_note_line (
    line_id character varying(50) NOT NULL,
    credit_note_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    return_id character varying(50) NOT NULL,
    return_number character varying(20) NOT NULL,
    shipment_line_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    item_code character varying(50) NOT NULL,
    item_name character varying(100) NOT NULL,
    unit_code character varying(30),
    quantity numeric(14,4) NOT NULL,
    unit_price numeric(14,4) NOT NULL,
    supply_amount numeric(18,0) NOT NULL,
    CONSTRAINT sales_credit_note_line_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT sales_credit_note_line_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT sales_credit_note_line_supply_amount_check CHECK ((supply_amount >= (0)::numeric)),
    CONSTRAINT sales_credit_note_line_unit_price_check CHECK ((unit_price >= (0)::numeric))
);

CREATE TABLE sales_invoice (
    invoice_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    invoice_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    tax_type character varying(20) NOT NULL,
    issue_date date NOT NULL,
    due_date date NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    partner_business_number character varying(10),
    partner_representative character varying(50),
    partner_address character varying(200),
    company_name character varying(100) NOT NULL,
    company_business_number character varying(10) NOT NULL,
    company_representative character varying(50),
    company_address character varying(200),
    supply_amount numeric(18,0) NOT NULL,
    tax_amount numeric(18,0) NOT NULL,
    total_amount numeric(18,0) NOT NULL,
    note character varying(500),
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_sales_invoice_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT sales_invoice_check CHECK ((due_date >= issue_date)),
    CONSTRAINT sales_invoice_check1 CHECK ((total_amount = (supply_amount + tax_amount))),
    CONSTRAINT sales_invoice_status_check CHECK (((status)::text = ANY ((ARRAY['issued'::character varying, 'cancelled'::character varying])::text[]))),
    CONSTRAINT sales_invoice_supply_amount_check CHECK ((supply_amount >= (0)::numeric)),
    CONSTRAINT sales_invoice_tax_amount_check CHECK ((tax_amount >= (0)::numeric)),
    CONSTRAINT sales_invoice_tax_type_check CHECK (((tax_type)::text = ANY ((ARRAY['taxable'::character varying, 'zero_rated'::character varying, 'exempt'::character varying])::text[])))
);

CREATE TABLE sales_invoice_line (
    line_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    shipment_id character varying(50) NOT NULL,
    shipment_number character varying(20) NOT NULL,
    shipment_line_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    item_code character varying(50) NOT NULL,
    item_name character varying(100) NOT NULL,
    unit_code character varying(30),
    quantity numeric(14,4) NOT NULL,
    unit_price numeric(14,4) NOT NULL,
    supply_amount numeric(18,0) NOT NULL,
    customer_item_code character varying(50),
    customer_item_name character varying(100),
    CONSTRAINT sales_invoice_line_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT sales_invoice_line_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT sales_invoice_line_supply_amount_check CHECK ((supply_amount >= (0)::numeric)),
    CONSTRAINT sales_invoice_line_unit_price_check CHECK ((unit_price >= (0)::numeric))
);

CREATE TABLE sales_order (
    sales_order_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    order_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    customer_reference character varying(50),
    order_date date NOT NULL,
    due_date date,
    note character varying(500),
    version bigint DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    confirmed_by character varying(50),
    confirmed_at timestamp with time zone,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    closed_by character varying(50),
    closed_at timestamp with time zone,
    close_reason character varying(500),
    credit_override_by character varying(50),
    credit_override_at timestamp with time zone,
    credit_override_reason character varying(500),
    CONSTRAINT ck_sales_order_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT ck_sales_order_closed CHECK ((((status)::text <> 'closed'::text) OR ((closed_at IS NOT NULL) AND (close_reason IS NOT NULL)))),
    CONSTRAINT ck_sales_order_confirmed CHECK ((((status)::text = 'quote'::text) OR (confirmed_at IS NOT NULL) OR ((status)::text = 'cancelled'::text))),
    CONSTRAINT ck_sales_order_credit_override CHECK ((((credit_override_at IS NULL) = (credit_override_reason IS NULL)) AND ((credit_override_at IS NULL) = (credit_override_by IS NULL)))),
    CONSTRAINT sales_order_check CHECK (((due_date IS NULL) OR (due_date >= order_date))),
    CONSTRAINT sales_order_status_check CHECK (((status)::text = ANY ((ARRAY['quote'::character varying, 'confirmed'::character varying, 'closed'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE sales_order_date_change (
    change_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    sales_order_id character varying(50) NOT NULL,
    line_id character varying(50),
    previous_date date,
    due_date date,
    reason character varying(500) NOT NULL,
    changed_by character varying(50) NOT NULL,
    changed_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_sales_order_date_change CHECK ((previous_date IS DISTINCT FROM due_date))
);

CREATE TABLE sales_order_line (
    line_id character varying(50) NOT NULL,
    sales_order_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    item_id character varying(50) NOT NULL,
    item_code character varying(50) NOT NULL,
    item_name character varying(100) NOT NULL,
    unit_code character varying(30),
    quantity numeric(14,4) NOT NULL,
    unit_price numeric(14,4) NOT NULL,
    note character varying(500),
    customer_item_code character varying(50),
    customer_item_name character varying(100),
    due_date date,
    CONSTRAINT sales_order_line_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT sales_order_line_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT sales_order_line_unit_price_check CHECK ((unit_price >= (0)::numeric))
);

CREATE TABLE sales_order_purchase (
    link_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    sales_order_id character varying(50) NOT NULL,
    request_id character varying(100) NOT NULL,
    purchase_order_id character varying(50) NOT NULL,
    supplier_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    quantity numeric(14,4) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    CONSTRAINT sales_order_purchase_quantity_check CHECK ((quantity > (0)::numeric))
);

CREATE TABLE sales_order_reservation (
    reservation_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    sales_order_id character varying(50) NOT NULL,
    order_line_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    lot_id character varying(50),
    lot_no character varying(100),
    location character varying(100),
    reserved_quantity numeric(14,4) NOT NULL,
    shipped_quantity numeric(14,4) DEFAULT 0 NOT NULL,
    released_quantity numeric(14,4) DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_sales_order_reservation_held CHECK (((shipped_quantity + released_quantity) <= reserved_quantity)),
    CONSTRAINT sales_order_reservation_released_quantity_check CHECK ((released_quantity >= (0)::numeric)),
    CONSTRAINT sales_order_reservation_reserved_quantity_check CHECK ((reserved_quantity > (0)::numeric)),
    CONSTRAINT sales_order_reservation_shipped_quantity_check CHECK ((shipped_quantity >= (0)::numeric))
);

CREATE TABLE sales_order_reservation_request (
    project_id character varying(50) NOT NULL,
    request_id character varying(100) NOT NULL,
    sales_order_id character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL
);

CREATE TABLE sales_price (
    price_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    partner_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    unit_price numeric(18,4) NOT NULL,
    note character varying(500),
    version bigint DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    CONSTRAINT sales_price_unit_price_check CHECK ((unit_price >= (0)::numeric))
);

CREATE TABLE sales_price_tier (
    tier_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    partner_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    min_quantity numeric(14,4) NOT NULL,
    valid_from date NOT NULL,
    valid_to date,
    unit_price numeric(18,4) NOT NULL,
    note character varying(500),
    version bigint DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    CONSTRAINT ck_sales_price_tier_period CHECK (((valid_to IS NULL) OR (valid_to >= valid_from))),
    CONSTRAINT sales_price_tier_min_quantity_check CHECK ((min_quantity >= (0)::numeric)),
    CONSTRAINT sales_price_tier_unit_price_check CHECK ((unit_price >= (0)::numeric))
);

CREATE TABLE sales_return (
    return_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    sales_order_id character varying(50) NOT NULL,
    shipment_id character varying(50) NOT NULL,
    shipment_line_id character varying(50) NOT NULL,
    order_line_id character varying(50) NOT NULL,
    return_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    item_id character varying(50) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    lot_no character varying(100),
    location character varying(100),
    quantity numeric(14,4) NOT NULL,
    replace_yn character varying(1) NOT NULL,
    returned_on date NOT NULL,
    reason character varying(500) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_sales_return_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT sales_return_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT sales_return_replace_yn_check CHECK (((replace_yn)::text = ANY ((ARRAY['Y'::character varying, 'N'::character varying])::text[]))),
    CONSTRAINT sales_return_status_check CHECK (((status)::text = ANY ((ARRAY['returned'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE sales_shipment (
    shipment_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    sales_order_id character varying(50) NOT NULL,
    shipment_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    shipped_on date NOT NULL,
    note character varying(500),
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    credit_override_by character varying(50),
    credit_override_at timestamp with time zone,
    credit_override_reason character varying(500),
    CONSTRAINT ck_sales_shipment_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT ck_sales_shipment_credit_override CHECK ((((credit_override_at IS NULL) = (credit_override_reason IS NULL)) AND ((credit_override_at IS NULL) = (credit_override_by IS NULL)))),
    CONSTRAINT sales_shipment_status_check CHECK (((status)::text = ANY ((ARRAY['shipped'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE sales_shipment_line (
    line_id character varying(50) NOT NULL,
    shipment_id character varying(50) NOT NULL,
    line_no integer NOT NULL,
    order_line_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    item_code character varying(50) NOT NULL,
    item_name character varying(100) NOT NULL,
    unit_code character varying(30),
    inventory_id character varying(50) NOT NULL,
    lot_id character varying(50),
    lot_no character varying(100),
    location character varying(100),
    quantity numeric(14,4) NOT NULL,
    unit_price numeric(14,4) NOT NULL,
    reservation_id character varying(50),
    reserved_quantity numeric(14,4) DEFAULT 0 NOT NULL,
    customer_item_code character varying(50),
    customer_item_name character varying(100),
    CONSTRAINT ck_sales_shipment_line_reserved CHECK (((reserved_quantity >= (0)::numeric) AND (reserved_quantity <= quantity) AND ((reservation_id IS NOT NULL) OR (reserved_quantity = (0)::numeric)))),
    CONSTRAINT sales_shipment_line_line_no_check CHECK ((line_no > 0)),
    CONSTRAINT sales_shipment_line_quantity_check CHECK ((quantity > (0)::numeric)),
    CONSTRAINT sales_shipment_line_unit_price_check CHECK ((unit_price >= (0)::numeric))
);

CREATE TABLE sales_write_off (
    write_off_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    write_off_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    written_off_on date NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    amount numeric(18,0) NOT NULL,
    reason character varying(500) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_sales_write_off_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT sales_write_off_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT sales_write_off_status_check CHECK (((status)::text = ANY ((ARRAY['issued'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE stock_alert (
    stock_alert_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    alert_type character varying(20) DEFAULT 'low'::character varying NOT NULL,
    severity character varying(20) DEFAULT 'warning'::character varying,
    threshold_value numeric(14,4) NOT NULL,
    actual_value numeric(14,4) NOT NULL,
    alert_message text,
    resolved_yn character(1) DEFAULT 'N'::bpchar,
    resolved_at timestamp with time zone,
    resolved_by character varying(50),
    triggered_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE stock_allocation (
    allocation_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    work_order_id character varying(50) NOT NULL,
    inventory_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    lot_id character varying(50),
    quantity numeric(14,4) NOT NULL,
    consumed_quantity numeric(14,4) DEFAULT 0 NOT NULL,
    released_quantity numeric(14,4) DEFAULT 0 NOT NULL,
    status character varying(20) DEFAULT 'open'::character varying NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    closed_at timestamp with time zone,
    CONSTRAINT ck_stock_allocation_closed CHECK ((((status)::text = 'open'::text) = (closed_at IS NULL))),
    CONSTRAINT ck_stock_allocation_quantity CHECK (((quantity > (0)::numeric) AND (consumed_quantity >= (0)::numeric) AND (released_quantity >= (0)::numeric) AND ((consumed_quantity + released_quantity) <= quantity))),
    CONSTRAINT ck_stock_allocation_settled CHECK ((((status)::text = 'open'::text) OR ((consumed_quantity + released_quantity) = quantity))),
    CONSTRAINT ck_stock_allocation_status CHECK (((status)::text = ANY ((ARRAY['open'::character varying, 'closed'::character varying])::text[])))
);

CREATE TABLE storage_location (
    location_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    parent_location_id character varying(50),
    location_code character varying(100) NOT NULL,
    location_name character varying(100),
    location_type character varying(20) NOT NULL,
    active_yn character(1) DEFAULT 'Y'::bpchar NOT NULL,
    note character varying(500),
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar NOT NULL,
    storage_condition character varying(100),
    CONSTRAINT ck_storage_location_active CHECK ((active_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT ck_storage_location_deleted CHECK ((deleted_yn = ANY (ARRAY['Y'::bpchar, 'N'::bpchar]))),
    CONSTRAINT ck_storage_location_not_own_parent CHECK (((parent_location_id IS NULL) OR ((parent_location_id)::text <> (location_id)::text))),
    CONSTRAINT ck_storage_location_type CHECK (((location_type)::text = ANY ((ARRAY['site'::character varying, 'warehouse'::character varying, 'zone'::character varying, 'location'::character varying, 'bin'::character varying])::text[])))
);

CREATE TABLE supplier (
    supplier_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    lead_time_days integer,
    note character varying(500),
    version bigint DEFAULT 0 NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_by character varying(50),
    updated_at timestamp with time zone,
    CONSTRAINT supplier_lead_time_days_check CHECK (((lead_time_days IS NULL) OR ((lead_time_days >= 0) AND (lead_time_days <= 365))))
);

CREATE TABLE supplier_item (
    supplier_item_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    supplier_id character varying(50) NOT NULL,
    supplier_item_code character varying(100),
    version bigint DEFAULT 0 NOT NULL,
    updated_by character varying(50) NOT NULL,
    updated_at timestamp with time zone NOT NULL,
    unit_price numeric(14,4),
    CONSTRAINT supplier_item_unit_price_check CHECK (((unit_price IS NULL) OR (unit_price >= (0)::numeric)))
);

CREATE TABLE supplier_payment (
    payment_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    paid_on date NOT NULL,
    amount numeric(18,0) NOT NULL,
    method character varying(20) NOT NULL,
    reference character varying(100),
    note character varying(500),
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_supplier_payment_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT supplier_payment_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT supplier_payment_method_check CHECK (((method)::text = ANY ((ARRAY['bank_transfer'::character varying, 'cash'::character varying, 'card'::character varying, 'bill'::character varying, 'offset'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT supplier_payment_status_check CHECK (((status)::text = ANY ((ARRAY['recorded'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE supplier_payment_allocation (
    allocation_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    amount numeric(18,0) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    released_at timestamp with time zone,
    CONSTRAINT supplier_payment_allocation_amount_check CHECK ((amount > (0)::numeric))
);

CREATE TABLE supplier_payment_credit (
    payment_id character varying(50) NOT NULL,
    return_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    amount numeric(18,0) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    released_at timestamp with time zone,
    CONSTRAINT supplier_payment_credit_amount_check CHECK ((amount > (0)::numeric))
);

CREATE TABLE supplier_payment_release (
    release_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_id character varying(50) NOT NULL,
    invoice_id character varying(50) NOT NULL,
    amount numeric(18,0) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    CONSTRAINT supplier_payment_release_amount_check CHECK ((amount > (0)::numeric))
);

CREATE TABLE supplier_refund (
    refund_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    payment_id character varying(50) NOT NULL,
    refund_number character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    refunded_on date NOT NULL,
    partner_id character varying(50) NOT NULL,
    partner_name character varying(100) NOT NULL,
    amount numeric(18,0) NOT NULL,
    method character varying(20) NOT NULL,
    reason character varying(500) NOT NULL,
    request_id character varying(100) NOT NULL,
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    cancelled_by character varying(50),
    cancelled_at timestamp with time zone,
    cancel_reason character varying(500),
    CONSTRAINT ck_supplier_refund_cancelled CHECK ((((status)::text <> 'cancelled'::text) OR ((cancelled_at IS NOT NULL) AND (cancel_reason IS NOT NULL)))),
    CONSTRAINT supplier_refund_amount_check CHECK ((amount > (0)::numeric)),
    CONSTRAINT supplier_refund_method_check CHECK (((method)::text = ANY ((ARRAY['bank_transfer'::character varying, 'cash'::character varying, 'other'::character varying])::text[]))),
    CONSTRAINT supplier_refund_status_check CHECK (((status)::text = ANY ((ARRAY['recorded'::character varying, 'cancelled'::character varying])::text[])))
);

CREATE TABLE unbilled_receipt_close (
    close_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    receipt_id character varying(50) NOT NULL,
    seq integer NOT NULL,
    action character varying(10) NOT NULL,
    reason character varying(500),
    request_id character varying(100) NOT NULL,
    acted_by character varying(50) NOT NULL,
    acted_at timestamp with time zone NOT NULL,
    CONSTRAINT unbilled_receipt_close_action_check CHECK (((action)::text = ANY ((ARRAY['close'::character varying, 'reopen'::character varying])::text[])))
);

CREATE TABLE unit_master (
    unit_id character varying(50) NOT NULL,
    unit_code character varying(20) NOT NULL,
    unit_name character varying(50) NOT NULL,
    unit_type character varying(30) NOT NULL,
    base_unit_code character varying(20),
    conversion_rate numeric(18,8) DEFAULT 1.0,
    active_yn character(1) DEFAULT 'Y'::bpchar,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE warehouse_task (
    task_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    task_no character varying(20) NOT NULL,
    task_type character varying(20) NOT NULL,
    status character varying(20) DEFAULT 'open'::character varying NOT NULL,
    inventory_id character varying(50) NOT NULL,
    item_id character varying(50) NOT NULL,
    lot_id character varying(50),
    quantity numeric(14,4) NOT NULL,
    from_location character varying(100),
    to_location character varying(100) NOT NULL,
    work_order_id character varying(50),
    note character varying(500),
    created_by character varying(50) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    finished_by character varying(50),
    finished_at timestamp with time zone,
    transfer_id character varying(50),
    cancel_reason character varying(500),
    assigned_to character varying(50),
    allocation_id character varying(50),
    CONSTRAINT ck_warehouse_task_allocation CHECK (((allocation_id IS NULL) OR (((task_type)::text = 'pick'::text) AND (work_order_id IS NOT NULL)))),
    CONSTRAINT ck_warehouse_task_finished CHECK ((((status)::text = 'open'::text) = (finished_at IS NULL))),
    CONSTRAINT ck_warehouse_task_quantity CHECK ((quantity > (0)::numeric)),
    CONSTRAINT ck_warehouse_task_status CHECK (((status)::text = ANY ((ARRAY['open'::character varying, 'done'::character varying, 'cancelled'::character varying])::text[]))),
    CONSTRAINT ck_warehouse_task_transfer CHECK ((((status)::text <> 'done'::text) OR (transfer_id IS NOT NULL))),
    CONSTRAINT ck_warehouse_task_type CHECK (((task_type)::text = ANY ((ARRAY['putaway'::character varying, 'pick'::character varying])::text[])))
);

CREATE TABLE work_order (
    work_order_id character varying(50) NOT NULL,
    project_id character varying(50) NOT NULL,
    workflow_id character varying(50),
    bom_id character varying(50),
    work_order_number character varying(50) NOT NULL,
    work_order_title character varying(100) NOT NULL,
    work_order_status character varying(20) DEFAULT 'draft'::character varying,
    priority character varying(20) DEFAULT 'normal'::character varying,
    target_item_id character varying(50),
    target_quantity numeric(14,4),
    planned_start_at timestamp with time zone,
    planned_end_at timestamp with time zone,
    actual_start_at timestamp with time zone,
    actual_end_at timestamp with time zone,
    instruction text,
    pdf_url character varying(255),
    assigned_to character varying(50),
    issued_by character varying(50),
    issued_at timestamp with time zone,
    approved_by character varying(50),
    approved_at timestamp with time zone,
    created_by character varying(50),
    updated_by character varying(50),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    deleted_yn character(1) DEFAULT 'N'::bpchar,
    equipment_id character varying(50),
    workflow_revision_id character varying(50),
    demand_type character varying(30),
    demand_id character varying(50),
    due_date date,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT ck_work_order_demand CHECK ((((demand_type IS NULL) AND (demand_id IS NULL)) OR (((demand_type)::text = 'sales_order_line'::text) AND (demand_id IS NOT NULL))))
);

ALTER TABLE ONLY accounting_profile
    ADD CONSTRAINT accounting_profile_pkey PRIMARY KEY (project_id);

ALTER TABLE ONLY bank_depositor_memory
    ADD CONSTRAINT bank_depositor_memory_pkey PRIMARY KEY (memory_id);

ALTER TABLE ONLY bank_payee_memory
    ADD CONSTRAINT bank_payee_memory_pkey PRIMARY KEY (memory_id);

ALTER TABLE ONLY billing_period_close
    ADD CONSTRAINT billing_period_close_pkey PRIMARY KEY (close_id);

ALTER TABLE ONLY billing_profile
    ADD CONSTRAINT billing_profile_pkey PRIMARY KEY (project_id);

ALTER TABLE ONLY bom_effectivity_change
    ADD CONSTRAINT bom_effectivity_change_pkey PRIMARY KEY (change_id);

ALTER TABLE inventory
    ADD CONSTRAINT ck_inventory_available_consistent CHECK (((available_quantity IS NULL) OR (available_quantity = (quantity - COALESCE(reserved_quantity, (0)::numeric))))) NOT VALID;

ALTER TABLE inventory
    ADD CONSTRAINT ck_inventory_quantity_non_negative CHECK ((quantity >= (0)::numeric)) NOT VALID;

ALTER TABLE inventory
    ADD CONSTRAINT ck_inventory_reserved_within_quantity CHECK (((COALESCE(reserved_quantity, (0)::numeric) >= (0)::numeric) AND (COALESCE(reserved_quantity, (0)::numeric) <= quantity))) NOT VALID;

ALTER TABLE ONLY collection_contact
    ADD CONSTRAINT collection_contact_pkey PRIMARY KEY (contact_id);

ALTER TABLE ONLY company_expense
    ADD CONSTRAINT company_expense_pkey PRIMARY KEY (expense_id);

ALTER TABLE ONLY credited_return
    ADD CONSTRAINT credited_return_pkey PRIMARY KEY (return_id);

ALTER TABLE ONLY customer_item_code
    ADD CONSTRAINT customer_item_code_pkey PRIMARY KEY (code_id);

ALTER TABLE ONLY customer_payment
    ADD CONSTRAINT customer_payment_pkey PRIMARY KEY (payment_id);

ALTER TABLE ONLY customer_refund
    ADD CONSTRAINT customer_refund_pkey PRIMARY KEY (refund_id);

ALTER TABLE ONLY expense_plan
    ADD CONSTRAINT expense_plan_pkey PRIMARY KEY (expense_plan_id);

ALTER TABLE ONLY integration_job
    ADD CONSTRAINT integration_job_pkey PRIMARY KEY (job_id);

ALTER TABLE ONLY inventory_count_plan_line
    ADD CONSTRAINT inventory_count_plan_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY inventory_count_plan
    ADD CONSTRAINT inventory_count_plan_pkey PRIMARY KEY (plan_id);

ALTER TABLE ONLY inventory_setting
    ADD CONSTRAINT inventory_setting_pkey PRIMARY KEY (project_id);

ALTER TABLE ONLY invoiced_receipt
    ADD CONSTRAINT invoiced_receipt_pkey PRIMARY KEY (receipt_id);

ALTER TABLE ONLY invoiced_shipment
    ADD CONSTRAINT invoiced_shipment_pkey PRIMARY KEY (shipment_id);

ALTER TABLE ONLY item_disposal_cost_history
    ADD CONSTRAINT item_disposal_cost_history_pkey PRIMARY KEY (item_disposal_cost_history_id);

ALTER TABLE ONLY item_disposal_cost
    ADD CONSTRAINT item_disposal_cost_pkey PRIMARY KEY (item_id);

ALTER TABLE ONLY item_setup_attributes
    ADD CONSTRAINT item_setup_attributes_pkey PRIMARY KEY (item_id);

ALTER TABLE ONLY lot_status_event
    ADD CONSTRAINT lot_status_event_pkey PRIMARY KEY (lot_status_event_id);

ALTER TABLE ONLY opportunity
    ADD CONSTRAINT opportunity_pkey PRIMARY KEY (opportunity_id);

ALTER TABLE ONLY outbox_delivery
    ADD CONSTRAINT outbox_delivery_pkey PRIMARY KEY (event_id, consumer);

ALTER TABLE ONLY outbox_event
    ADD CONSTRAINT outbox_event_pkey PRIMARY KEY (event_id);

ALTER TABLE ONLY partner
    ADD CONSTRAINT partner_pkey PRIMARY KEY (partner_id);

ALTER TABLE ONLY payment_allocation
    ADD CONSTRAINT payment_allocation_pkey PRIMARY KEY (allocation_id);

ALTER TABLE ONLY payment_release
    ADD CONSTRAINT payment_release_pkey PRIMARY KEY (release_id);

ALTER TABLE ONLY bom_header
    ADD CONSTRAINT pk_bom_header PRIMARY KEY (bom_id);

ALTER TABLE ONLY bom_line
    ADD CONSTRAINT pk_bom_line PRIMARY KEY (bom_line_id);

ALTER TABLE ONLY flow_rule
    ADD CONSTRAINT pk_flow_rule PRIMARY KEY (rule_id);

ALTER TABLE ONLY inspection_standard
    ADD CONSTRAINT pk_inspection_standard PRIMARY KEY (standard_id);

ALTER TABLE ONLY inventory
    ADD CONSTRAINT pk_inventory PRIMARY KEY (inventory_id);

ALTER TABLE ONLY inventory_transaction
    ADD CONSTRAINT pk_inventory_transaction PRIMARY KEY (inventory_transaction_id);

ALTER TABLE ONLY item
    ADD CONSTRAINT pk_item PRIMARY KEY (item_id);

ALTER TABLE ONLY item_cost_history
    ADD CONSTRAINT pk_item_cost_history PRIMARY KEY (item_cost_history_id);

ALTER TABLE ONLY lot_master
    ADD CONSTRAINT pk_lot_master PRIMARY KEY (lot_id);

ALTER TABLE ONLY lot_trace
    ADD CONSTRAINT pk_lot_trace PRIMARY KEY (lot_trace_id);

ALTER TABLE ONLY nonconformity
    ADD CONSTRAINT pk_nonconformity PRIMARY KEY (nonconformity_id);

ALTER TABLE ONLY place_safety_stock
    ADD CONSTRAINT pk_place_safety_stock PRIMARY KEY (place_safety_stock_id);

ALTER TABLE ONLY production_run
    ADD CONSTRAINT pk_production_run PRIMARY KEY (production_run_id);

ALTER TABLE ONLY project
    ADD CONSTRAINT pk_project PRIMARY KEY (project_id);

ALTER TABLE ONLY quality_inspection
    ADD CONSTRAINT pk_quality_inspection PRIMARY KEY (inspection_id);

ALTER TABLE ONLY stock_alert
    ADD CONSTRAINT pk_stock_alert PRIMARY KEY (stock_alert_id);

ALTER TABLE ONLY stock_allocation
    ADD CONSTRAINT pk_stock_allocation PRIMARY KEY (allocation_id);

ALTER TABLE ONLY storage_location
    ADD CONSTRAINT pk_storage_location PRIMARY KEY (location_id);

ALTER TABLE ONLY unit_master
    ADD CONSTRAINT pk_unit_master PRIMARY KEY (unit_id);

ALTER TABLE ONLY warehouse_task
    ADD CONSTRAINT pk_warehouse_task PRIMARY KEY (task_id);

ALTER TABLE ONLY work_order
    ADD CONSTRAINT pk_work_order PRIMARY KEY (work_order_id);

ALTER TABLE ONLY production_run
    ADD CONSTRAINT production_run_run_number_key UNIQUE (run_number);

ALTER TABLE ONLY project_edition
    ADD CONSTRAINT project_edition_pkey PRIMARY KEY (project_id);

ALTER TABLE ONLY project_product_move
    ADD CONSTRAINT project_product_move_pkey PRIMARY KEY (project_id, product);

ALTER TABLE ONLY purchase_approval_step
    ADD CONSTRAINT purchase_approval_step_pkey PRIMARY KEY (step_id);

ALTER TABLE ONLY purchase_cost
    ADD CONSTRAINT purchase_cost_pkey PRIMARY KEY (cost_id);

ALTER TABLE ONLY purchase_cost_share
    ADD CONSTRAINT purchase_cost_share_pkey PRIMARY KEY (share_id);

ALTER TABLE ONLY purchase_credit_change
    ADD CONSTRAINT purchase_credit_change_pkey PRIMARY KEY (change_id);

ALTER TABLE ONLY purchase_credit_note_credit
    ADD CONSTRAINT purchase_credit_note_credit_pkey PRIMARY KEY (credit_note_id, return_id);

ALTER TABLE ONLY purchase_credit_note_line
    ADD CONSTRAINT purchase_credit_note_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY purchase_credit_note
    ADD CONSTRAINT purchase_credit_note_pkey PRIMARY KEY (credit_note_id);

ALTER TABLE ONLY purchase_credit
    ADD CONSTRAINT purchase_credit_pkey PRIMARY KEY (return_id);

ALTER TABLE ONLY purchase_invoice_line
    ADD CONSTRAINT purchase_invoice_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY purchase_invoice
    ADD CONSTRAINT purchase_invoice_pkey PRIMARY KEY (invoice_id);

ALTER TABLE ONLY purchase_order_approval
    ADD CONSTRAINT purchase_order_approval_pkey PRIMARY KEY (approval_id);

ALTER TABLE ONLY purchase_order_date_change
    ADD CONSTRAINT purchase_order_date_change_pkey PRIMARY KEY (change_id);

ALTER TABLE ONLY purchase_order_line
    ADD CONSTRAINT purchase_order_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY purchase_order
    ADD CONSTRAINT purchase_order_pkey PRIMARY KEY (purchase_order_id);

ALTER TABLE ONLY purchase_receipt
    ADD CONSTRAINT purchase_receipt_pkey PRIMARY KEY (receipt_id);

ALTER TABLE ONLY purchase_return
    ADD CONSTRAINT purchase_return_pkey PRIMARY KEY (return_id);

ALTER TABLE ONLY purchase_setting
    ADD CONSTRAINT purchase_setting_pkey PRIMARY KEY (project_id);

ALTER TABLE ONLY sales_credit_note_allowance
    ADD CONSTRAINT sales_credit_note_allowance_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY sales_credit_note_line
    ADD CONSTRAINT sales_credit_note_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY sales_credit_note
    ADD CONSTRAINT sales_credit_note_pkey PRIMARY KEY (credit_note_id);

ALTER TABLE ONLY sales_invoice_line
    ADD CONSTRAINT sales_invoice_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY sales_invoice
    ADD CONSTRAINT sales_invoice_pkey PRIMARY KEY (invoice_id);

ALTER TABLE ONLY sales_order_date_change
    ADD CONSTRAINT sales_order_date_change_pkey PRIMARY KEY (change_id);

ALTER TABLE ONLY sales_order_line
    ADD CONSTRAINT sales_order_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY sales_order
    ADD CONSTRAINT sales_order_pkey PRIMARY KEY (sales_order_id);

ALTER TABLE ONLY sales_order_purchase
    ADD CONSTRAINT sales_order_purchase_pkey PRIMARY KEY (link_id);

ALTER TABLE ONLY sales_order_reservation
    ADD CONSTRAINT sales_order_reservation_pkey PRIMARY KEY (reservation_id);

ALTER TABLE ONLY sales_order_reservation_request
    ADD CONSTRAINT sales_order_reservation_request_pkey PRIMARY KEY (project_id, request_id);

ALTER TABLE ONLY sales_price
    ADD CONSTRAINT sales_price_pkey PRIMARY KEY (price_id);

ALTER TABLE ONLY sales_price_tier
    ADD CONSTRAINT sales_price_tier_pkey PRIMARY KEY (tier_id);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT sales_return_pkey PRIMARY KEY (return_id);

ALTER TABLE ONLY sales_shipment_line
    ADD CONSTRAINT sales_shipment_line_pkey PRIMARY KEY (line_id);

ALTER TABLE ONLY sales_shipment
    ADD CONSTRAINT sales_shipment_pkey PRIMARY KEY (shipment_id);

ALTER TABLE ONLY sales_write_off
    ADD CONSTRAINT sales_write_off_pkey PRIMARY KEY (write_off_id);

ALTER TABLE ONLY supplier_item
    ADD CONSTRAINT supplier_item_pkey PRIMARY KEY (supplier_item_id);

ALTER TABLE ONLY supplier_payment_allocation
    ADD CONSTRAINT supplier_payment_allocation_pkey PRIMARY KEY (allocation_id);

ALTER TABLE ONLY supplier_payment_credit
    ADD CONSTRAINT supplier_payment_credit_pkey PRIMARY KEY (payment_id, return_id);

ALTER TABLE ONLY supplier_payment
    ADD CONSTRAINT supplier_payment_pkey PRIMARY KEY (payment_id);

ALTER TABLE ONLY supplier_payment_release
    ADD CONSTRAINT supplier_payment_release_pkey PRIMARY KEY (release_id);

ALTER TABLE ONLY supplier
    ADD CONSTRAINT supplier_pkey PRIMARY KEY (supplier_id);

ALTER TABLE ONLY supplier_refund
    ADD CONSTRAINT supplier_refund_pkey PRIMARY KEY (refund_id);

ALTER TABLE ONLY unbilled_receipt_close
    ADD CONSTRAINT unbilled_receipt_close_pkey PRIMARY KEY (close_id);

ALTER TABLE ONLY bank_depositor_memory
    ADD CONSTRAINT uq_bank_depositor_memory UNIQUE (project_id, depositor_key, partner_id);

ALTER TABLE ONLY bank_payee_memory
    ADD CONSTRAINT uq_bank_payee_memory UNIQUE (project_id, payee_key, partner_id);

ALTER TABLE ONLY billing_period_close
    ADD CONSTRAINT uq_billing_period_close_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY billing_period_close
    ADD CONSTRAINT uq_billing_period_close_seq UNIQUE (project_id, seq);

ALTER TABLE ONLY bom_effectivity_change
    ADD CONSTRAINT uq_bom_effectivity_request UNIQUE (bom_id, request_id);

ALTER TABLE ONLY bom_effectivity_change
    ADD CONSTRAINT uq_bom_effectivity_version UNIQUE (bom_id, period_version);

ALTER TABLE ONLY collection_contact
    ADD CONSTRAINT uq_collection_contact_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY company_expense
    ADD CONSTRAINT uq_company_expense_number UNIQUE (project_id, expense_number);

ALTER TABLE ONLY company_expense
    ADD CONSTRAINT uq_company_expense_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY customer_item_code
    ADD CONSTRAINT uq_customer_item_code_item UNIQUE (project_id, partner_id, item_id);

ALTER TABLE ONLY customer_payment
    ADD CONSTRAINT uq_customer_payment_number UNIQUE (project_id, payment_number);

ALTER TABLE ONLY customer_payment
    ADD CONSTRAINT uq_customer_payment_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY customer_refund
    ADD CONSTRAINT uq_customer_refund_number UNIQUE (project_id, refund_number);

ALTER TABLE ONLY customer_refund
    ADD CONSTRAINT uq_customer_refund_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY inventory_count_plan_line
    ADD CONSTRAINT uq_inventory_count_plan_record UNIQUE (plan_id, inventory_id);

ALTER TABLE ONLY inventory_count_plan
    ADD CONSTRAINT uq_inventory_count_plan_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY opportunity
    ADD CONSTRAINT uq_opportunity_number UNIQUE (project_id, opportunity_number);

ALTER TABLE ONLY payment_allocation
    ADD CONSTRAINT uq_payment_allocation UNIQUE (payment_id, invoice_id, request_id);

ALTER TABLE ONLY payment_release
    ADD CONSTRAINT uq_payment_release UNIQUE (project_id, request_id, payment_id, invoice_id);

ALTER TABLE ONLY purchase_approval_step
    ADD CONSTRAINT uq_purchase_approval_step_approver UNIQUE (project_id, approver_id);

ALTER TABLE ONLY purchase_approval_step
    ADD CONSTRAINT uq_purchase_approval_step_no UNIQUE (project_id, step_no);

ALTER TABLE ONLY purchase_cost
    ADD CONSTRAINT uq_purchase_cost_number UNIQUE (project_id, cost_number);

ALTER TABLE ONLY purchase_cost
    ADD CONSTRAINT uq_purchase_cost_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY purchase_cost_share
    ADD CONSTRAINT uq_purchase_cost_share UNIQUE (cost_id, receipt_id);

ALTER TABLE ONLY purchase_credit_note_line
    ADD CONSTRAINT uq_purchase_credit_note_line UNIQUE (credit_note_id, line_no);

ALTER TABLE ONLY purchase_credit_note
    ADD CONSTRAINT uq_purchase_credit_note_number UNIQUE (project_id, credit_number);

ALTER TABLE ONLY purchase_credit_note
    ADD CONSTRAINT uq_purchase_credit_note_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY purchase_invoice_line
    ADD CONSTRAINT uq_purchase_invoice_line UNIQUE (invoice_id, line_no);

ALTER TABLE ONLY purchase_invoice
    ADD CONSTRAINT uq_purchase_invoice_number UNIQUE (project_id, invoice_number);

ALTER TABLE ONLY purchase_invoice
    ADD CONSTRAINT uq_purchase_invoice_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY purchase_order_approval
    ADD CONSTRAINT uq_purchase_order_approval UNIQUE (purchase_order_id, approver_id);

ALTER TABLE ONLY purchase_order_line
    ADD CONSTRAINT uq_purchase_order_line_item UNIQUE (purchase_order_id, item_id);

ALTER TABLE ONLY purchase_order_line
    ADD CONSTRAINT uq_purchase_order_line_no UNIQUE (purchase_order_id, line_no);

ALTER TABLE ONLY purchase_order
    ADD CONSTRAINT uq_purchase_order_number UNIQUE (project_id, order_number);

ALTER TABLE ONLY purchase_return
    ADD CONSTRAINT uq_purchase_return_request UNIQUE (purchase_order_id, request_id);

ALTER TABLE ONLY sales_credit_note_allowance
    ADD CONSTRAINT uq_sales_credit_note_allowance UNIQUE (credit_note_id, line_no);

ALTER TABLE ONLY sales_credit_note_line
    ADD CONSTRAINT uq_sales_credit_note_line UNIQUE (credit_note_id, line_no);

ALTER TABLE ONLY sales_credit_note
    ADD CONSTRAINT uq_sales_credit_note_number UNIQUE (project_id, credit_number);

ALTER TABLE ONLY sales_credit_note
    ADD CONSTRAINT uq_sales_credit_note_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY sales_invoice_line
    ADD CONSTRAINT uq_sales_invoice_line UNIQUE (invoice_id, line_no);

ALTER TABLE ONLY sales_invoice
    ADD CONSTRAINT uq_sales_invoice_number UNIQUE (project_id, invoice_number);

ALTER TABLE ONLY sales_invoice
    ADD CONSTRAINT uq_sales_invoice_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY sales_order_line
    ADD CONSTRAINT uq_sales_order_line UNIQUE (sales_order_id, line_no);

ALTER TABLE ONLY sales_order
    ADD CONSTRAINT uq_sales_order_number UNIQUE (project_id, order_number);

ALTER TABLE ONLY sales_order_purchase
    ADD CONSTRAINT uq_sales_order_purchase_request UNIQUE (sales_order_id, request_id, item_id);

ALTER TABLE ONLY sales_order_reservation
    ADD CONSTRAINT uq_sales_order_reservation UNIQUE (order_line_id, inventory_id);

ALTER TABLE ONLY sales_price
    ADD CONSTRAINT uq_sales_price UNIQUE (project_id, partner_id, item_id);

ALTER TABLE ONLY sales_price_tier
    ADD CONSTRAINT uq_sales_price_tier_start UNIQUE (project_id, partner_id, item_id, min_quantity, valid_from);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT uq_sales_return_number UNIQUE (project_id, return_number);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT uq_sales_return_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY sales_shipment_line
    ADD CONSTRAINT uq_sales_shipment_line UNIQUE (shipment_id, line_no);

ALTER TABLE ONLY sales_shipment
    ADD CONSTRAINT uq_sales_shipment_number UNIQUE (project_id, shipment_number);

ALTER TABLE ONLY sales_shipment
    ADD CONSTRAINT uq_sales_shipment_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY sales_write_off
    ADD CONSTRAINT uq_sales_write_off_number UNIQUE (project_id, write_off_number);

ALTER TABLE ONLY sales_write_off
    ADD CONSTRAINT uq_sales_write_off_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY supplier_item
    ADD CONSTRAINT uq_supplier_item UNIQUE (project_id, item_id);

ALTER TABLE ONLY supplier_payment_allocation
    ADD CONSTRAINT uq_supplier_payment_allocation UNIQUE (payment_id, invoice_id, request_id);

ALTER TABLE ONLY supplier_payment
    ADD CONSTRAINT uq_supplier_payment_number UNIQUE (project_id, payment_number);

ALTER TABLE ONLY supplier_payment_release
    ADD CONSTRAINT uq_supplier_payment_release UNIQUE (project_id, request_id, payment_id, invoice_id);

ALTER TABLE ONLY supplier_payment
    ADD CONSTRAINT uq_supplier_payment_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY supplier_refund
    ADD CONSTRAINT uq_supplier_refund_number UNIQUE (project_id, refund_number);

ALTER TABLE ONLY supplier_refund
    ADD CONSTRAINT uq_supplier_refund_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY unbilled_receipt_close
    ADD CONSTRAINT uq_unbilled_receipt_close_request UNIQUE (project_id, request_id);

ALTER TABLE ONLY unbilled_receipt_close
    ADD CONSTRAINT uq_unbilled_receipt_close_seq UNIQUE (receipt_id, seq);

ALTER TABLE ONLY place_safety_stock
    ADD CONSTRAINT ux_place_safety_stock_item_location UNIQUE (item_id, location_id);

ALTER TABLE ONLY work_order
    ADD CONSTRAINT work_order_work_order_number_key UNIQUE (work_order_number);

CREATE INDEX idx_bom_effectivity_history ON bom_effectivity_change USING btree (bom_id, period_version DESC);

CREATE INDEX idx_bom_header_project_id ON bom_header USING btree (project_id);

CREATE INDEX idx_bom_header_target_item_id ON bom_header USING btree (target_item_id);

CREATE INDEX idx_collection_contact_partner ON collection_contact USING btree (project_id, partner_id, contacted_on);

CREATE INDEX idx_customer_payment_page ON customer_payment USING btree (project_id, created_at, payment_id);

CREATE INDEX idx_flow_rule_enabled_yn ON flow_rule USING btree (enabled_yn);

CREATE INDEX idx_flow_rule_project_id ON flow_rule USING btree (project_id);

CREATE INDEX idx_flow_rule_target ON flow_rule USING btree (target_type, target_id);

CREATE INDEX idx_inspection_standard_project ON inspection_standard USING btree (project_id);

CREATE INDEX idx_integration_job_due ON integration_job USING btree (next_run_at) WHERE (schedule_enabled AND (deleted_yn = 'N'::bpchar));

CREATE INDEX idx_integration_job_project ON integration_job USING btree (project_id) WHERE (deleted_yn = 'N'::bpchar);

CREATE INDEX idx_inventory_created_by ON inventory USING btree (created_by);

CREATE INDEX idx_inventory_item_id ON inventory USING btree (item_id);

CREATE INDEX idx_inventory_last_checked_by ON inventory USING btree (last_checked_by);

CREATE INDEX idx_inventory_lot_id ON inventory USING btree (lot_id);

CREATE INDEX idx_inventory_page ON inventory USING btree (project_id, created_at, inventory_id);

CREATE INDEX idx_inventory_project_id ON inventory USING btree (project_id);

CREATE INDEX idx_inventory_transaction_created_by ON inventory_transaction USING btree (created_by);

CREATE INDEX idx_inventory_transaction_inventory_id ON inventory_transaction USING btree (inventory_id);

CREATE INDEX idx_inventory_transaction_item_id ON inventory_transaction USING btree (item_id);

CREATE INDEX idx_inventory_transaction_lot_id ON inventory_transaction USING btree (lot_id);

CREATE INDEX idx_inventory_transaction_project_created ON inventory_transaction USING btree (project_id, created_at, inventory_transaction_id);

CREATE INDEX idx_inventory_transaction_project_id ON inventory_transaction USING btree (project_id);

CREATE INDEX idx_inventory_transaction_reference_id ON inventory_transaction USING btree (reference_id);

CREATE INDEX idx_inventory_updated_by ON inventory USING btree (updated_by);

CREATE INDEX idx_item_created_by ON item USING btree (created_by);

CREATE INDEX idx_item_domain_resource_type_id ON item USING btree (domain_resource_type_id);

CREATE INDEX idx_item_project_id ON item USING btree (project_id);

CREATE INDEX idx_item_unit_id ON item USING btree (unit_id);

CREATE INDEX idx_item_updated_by ON item USING btree (updated_by);

CREATE INDEX idx_lot_master_inventory_id ON lot_master USING btree (inventory_id);

CREATE INDEX idx_lot_master_item_id ON lot_master USING btree (item_id);

CREATE INDEX idx_lot_master_page ON lot_master USING btree (project_id, created_at, lot_id);

CREATE INDEX idx_lot_master_production_run_id ON lot_master USING btree (production_run_id);

CREATE INDEX idx_lot_master_project_id ON lot_master USING btree (project_id);

CREATE INDEX idx_lot_trace_child_lot_id ON lot_trace USING btree (child_lot_id);

CREATE INDEX idx_lot_trace_parent_lot_id ON lot_trace USING btree (parent_lot_id);

CREATE INDEX idx_lot_trace_process_id ON lot_trace USING btree (process_id);

CREATE INDEX idx_lot_trace_production_run_id ON lot_trace USING btree (production_run_id);

CREATE INDEX idx_lot_trace_project_id ON lot_trace USING btree (project_id);

CREATE INDEX idx_nonconformity_page ON nonconformity USING btree (project_id, raised_at, nonconformity_id);

CREATE INDEX idx_opportunity_page ON opportunity USING btree (project_id, created_at, opportunity_id);

CREATE INDEX idx_outbox_event_aggregate ON outbox_event USING btree (aggregate_id, aggregate_version);

CREATE INDEX idx_outbox_event_due ON outbox_event USING btree (next_attempt_at, occurred_at) WHERE ((status)::text = 'pending'::text);

CREATE INDEX idx_production_run_bom_id ON production_run USING btree (bom_id);

CREATE INDEX idx_production_run_bottleneck_process_id ON production_run USING btree (bottleneck_process_id);

CREATE INDEX idx_production_run_created_by ON production_run USING btree (created_by);

CREATE INDEX idx_production_run_finished_by ON production_run USING btree (finished_by);

CREATE INDEX idx_production_run_page ON production_run USING btree (workflow_id, created_at, production_run_id);

CREATE INDEX idx_production_run_project_id ON production_run USING btree (project_id);

CREATE INDEX idx_production_run_started_by ON production_run USING btree (started_by);

CREATE INDEX idx_production_run_target_item_id ON production_run USING btree (target_item_id);

CREATE INDEX idx_production_run_updated_by ON production_run USING btree (updated_by);

CREATE INDEX idx_production_run_work_order_id ON production_run USING btree (work_order_id);

CREATE INDEX idx_production_run_workflow_id ON production_run USING btree (workflow_id);

CREATE INDEX idx_production_run_workflow_revision_id ON production_run USING btree (workflow_revision_id);

CREATE INDEX idx_project_created_by ON project USING btree (created_by);

CREATE INDEX idx_project_current_workflow_id ON project USING btree (current_workflow_id);

CREATE INDEX idx_project_owner_id ON project USING btree (owner_id);

CREATE INDEX idx_project_updated_by ON project USING btree (updated_by);

CREATE INDEX idx_purchase_invoice_page ON purchase_invoice USING btree (project_id, created_at, invoice_id);

CREATE INDEX idx_quality_inspection_inspected_by ON quality_inspection USING btree (inspected_by);

CREATE INDEX idx_quality_inspection_item_id ON quality_inspection USING btree (item_id);

CREATE INDEX idx_quality_inspection_lot_id ON quality_inspection USING btree (lot_id);

CREATE INDEX idx_quality_inspection_page ON quality_inspection USING btree (project_id, inspected_at, inspection_id);

CREATE INDEX idx_quality_inspection_process_id ON quality_inspection USING btree (process_id);

CREATE INDEX idx_quality_inspection_production_run_id ON quality_inspection USING btree (production_run_id);

CREATE INDEX idx_quality_inspection_project_id ON quality_inspection USING btree (project_id);

CREATE INDEX idx_sales_invoice_page ON sales_invoice USING btree (project_id, created_at, invoice_id);

CREATE INDEX idx_sales_order_page ON sales_order USING btree (project_id, created_at, sales_order_id);

CREATE INDEX idx_stock_alert_inventory_id ON stock_alert USING btree (inventory_id);

CREATE INDEX idx_stock_alert_item_id ON stock_alert USING btree (item_id);

CREATE INDEX idx_stock_alert_project_id ON stock_alert USING btree (project_id);

CREATE INDEX idx_stock_alert_resolved_by ON stock_alert USING btree (resolved_by);

CREATE INDEX idx_stock_allocation_inventory ON stock_allocation USING btree (inventory_id) WHERE ((status)::text = 'open'::text);

CREATE INDEX idx_stock_allocation_order ON stock_allocation USING btree (work_order_id, status);

CREATE INDEX idx_storage_location_parent ON storage_location USING btree (parent_location_id);

CREATE INDEX idx_supplier_payment_page ON supplier_payment USING btree (project_id, created_at, payment_id);

CREATE INDEX idx_warehouse_task_page ON warehouse_task USING btree (project_id, created_at, task_id);

CREATE INDEX idx_warehouse_task_project_status ON warehouse_task USING btree (project_id, status);

CREATE INDEX idx_work_order_approved_by ON work_order USING btree (approved_by);

CREATE INDEX idx_work_order_assigned_to ON work_order USING btree (assigned_to);

CREATE INDEX idx_work_order_bom_id ON work_order USING btree (bom_id);

CREATE INDEX idx_work_order_created_by ON work_order USING btree (created_by);

CREATE INDEX idx_work_order_equipment_id ON work_order USING btree (equipment_id);

CREATE INDEX idx_work_order_issued_by ON work_order USING btree (issued_by);

CREATE INDEX idx_work_order_page ON work_order USING btree (project_id, created_at, work_order_id);

CREATE INDEX idx_work_order_project_id ON work_order USING btree (project_id);

CREATE INDEX idx_work_order_target_item_id ON work_order USING btree (target_item_id);

CREATE INDEX idx_work_order_updated_by ON work_order USING btree (updated_by);

CREATE INDEX idx_work_order_workflow_id ON work_order USING btree (workflow_id);

CREATE INDEX ix_company_expense_spent_on ON company_expense USING btree (project_id, spent_on);

CREATE INDEX ix_credited_return_credit_note ON credited_return USING btree (credit_note_id);

CREATE INDEX ix_customer_payment_partner ON customer_payment USING btree (project_id, partner_id, status);

CREATE INDEX ix_customer_refund_payment ON customer_refund USING btree (payment_id);

CREATE INDEX ix_expense_plan_project ON expense_plan USING btree (project_id);

CREATE INDEX ix_inventory_count_plan_project ON inventory_count_plan USING btree (project_id, created_at DESC);

CREATE INDEX ix_invoiced_receipt_invoice ON invoiced_receipt USING btree (invoice_id);

CREATE INDEX ix_invoiced_shipment_invoice ON invoiced_shipment USING btree (invoice_id);

CREATE INDEX ix_item_cost_history_item ON item_cost_history USING btree (item_id, changed_at);

CREATE INDEX ix_item_disposal_cost_history_item ON item_disposal_cost_history USING btree (item_id, changed_at);

CREATE INDEX ix_lot_status_event_lot ON lot_status_event USING btree (lot_id, created_at);

CREATE INDEX ix_opportunity_partner ON opportunity USING btree (project_id, partner_id);

CREATE INDEX ix_partner_business_number ON partner USING btree (project_id, business_number) WHERE (business_number IS NOT NULL);

CREATE INDEX ix_payment_allocation_invoice ON payment_allocation USING btree (invoice_id);

CREATE INDEX ix_payment_allocation_payment ON payment_allocation USING btree (payment_id);

CREATE INDEX ix_payment_allocation_project ON payment_allocation USING btree (project_id) WHERE (released_at IS NULL);

CREATE INDEX ix_payment_release_payment ON payment_release USING btree (payment_id);

CREATE INDEX ix_place_safety_stock_project ON place_safety_stock USING btree (project_id);

CREATE INDEX ix_project_organization ON project USING btree (organization_id);

CREATE INDEX ix_purchase_cost_share_receipt ON purchase_cost_share USING btree (receipt_id);

CREATE INDEX ix_purchase_credit_change_order ON purchase_credit_change USING btree (purchase_order_id);

CREATE INDEX ix_purchase_credit_note_credit_return ON purchase_credit_note_credit USING btree (return_id) WHERE (released_at IS NULL);

CREATE INDEX ix_purchase_credit_note_invoice ON purchase_credit_note USING btree (invoice_id);

CREATE INDEX ix_purchase_credit_note_line_invoice_line ON purchase_credit_note_line USING btree (invoice_line_id);

CREATE INDEX ix_purchase_credit_order ON purchase_credit USING btree (purchase_order_id);

CREATE INDEX ix_purchase_invoice_partner ON purchase_invoice USING btree (project_id, partner_id, status);

CREATE INDEX ix_purchase_order_date_change_order ON purchase_order_date_change USING btree (purchase_order_id, changed_at);

CREATE INDEX ix_purchase_order_project ON purchase_order USING btree (project_id, created_at);

CREATE INDEX ix_purchase_order_supplier ON purchase_order USING btree (project_id, supplier_id) WHERE (supplier_id IS NOT NULL);

CREATE INDEX ix_purchase_receipt_order ON purchase_receipt USING btree (purchase_order_id, request_id);

CREATE INDEX ix_purchase_return_line ON purchase_return USING btree (line_id);

CREATE INDEX ix_sales_credit_note_allowance_invoice_line ON sales_credit_note_allowance USING btree (invoice_line_id);

CREATE INDEX ix_sales_credit_note_allowance_shipment_line ON sales_credit_note_allowance USING btree (shipment_line_id);

CREATE INDEX ix_sales_credit_note_invoice ON sales_credit_note USING btree (invoice_id);

CREATE INDEX ix_sales_invoice_issue_date ON sales_invoice USING btree (project_id, issue_date);

CREATE INDEX ix_sales_invoice_partner ON sales_invoice USING btree (project_id, partner_id, status);

CREATE INDEX ix_sales_order_date_change_order ON sales_order_date_change USING btree (sales_order_id, changed_at);

CREATE INDEX ix_sales_order_partner ON sales_order USING btree (project_id, partner_id);

CREATE INDEX ix_sales_order_project ON sales_order USING btree (project_id, status);

CREATE INDEX ix_sales_order_reservation_order ON sales_order_reservation USING btree (sales_order_id);

CREATE INDEX ix_sales_return_order ON sales_return USING btree (sales_order_id);

CREATE INDEX ix_sales_return_shipment_line ON sales_return USING btree (shipment_line_id);

CREATE INDEX ix_sales_shipment_line_order_line ON sales_shipment_line USING btree (order_line_id);

CREATE INDEX ix_sales_shipment_order ON sales_shipment USING btree (sales_order_id);

CREATE INDEX ix_sales_write_off_invoice ON sales_write_off USING btree (invoice_id);

CREATE INDEX ix_supplier_item_supplier ON supplier_item USING btree (supplier_id);

CREATE INDEX ix_supplier_payment_allocation_invoice ON supplier_payment_allocation USING btree (invoice_id);

CREATE INDEX ix_supplier_payment_allocation_payment ON supplier_payment_allocation USING btree (payment_id);

CREATE INDEX ix_supplier_payment_allocation_project ON supplier_payment_allocation USING btree (project_id) WHERE (released_at IS NULL);

CREATE INDEX ix_supplier_payment_credit_return ON supplier_payment_credit USING btree (return_id) WHERE (released_at IS NULL);

CREATE INDEX ix_supplier_payment_partner ON supplier_payment USING btree (project_id, partner_id, status);

CREATE INDEX ix_supplier_payment_release_payment ON supplier_payment_release USING btree (payment_id);

CREATE INDEX ix_supplier_refund_payment ON supplier_refund USING btree (payment_id);

CREATE INDEX ix_unbilled_receipt_close_project ON unbilled_receipt_close USING btree (project_id, acted_at, close_id);

CREATE INDEX ix_warehouse_task_open_allocation ON warehouse_task USING btree (allocation_id) WHERE (((status)::text = 'open'::text) AND (allocation_id IS NOT NULL));

CREATE INDEX ix_work_order_demand ON work_order USING btree (project_id, demand_type, demand_id) WHERE (demand_type IS NOT NULL);

CREATE UNIQUE INDEX uq_bom_header_revision ON bom_header USING btree (project_id, target_item_id, bom_version) WHERE (deleted_yn = 'N'::bpchar);

CREATE UNIQUE INDEX uq_company_expense_plan_month ON company_expense USING btree (expense_plan_id, plan_month) WHERE ((status)::text = 'recorded'::text);

CREATE UNIQUE INDEX uq_customer_item_code_code ON customer_item_code USING btree (project_id, partner_id, lower((customer_item_code)::text));

CREATE UNIQUE INDEX uq_inspection_standard_check ON inspection_standard USING btree (item_id, lower((inspection_type)::text), stage) WHERE (deleted_yn = 'N'::bpchar);

CREATE UNIQUE INDEX uq_inventory_item_location_lot ON inventory USING btree (project_id, item_id, COALESCE(location, ''::character varying), lot_id) WHERE ((lot_id IS NOT NULL) AND (deleted_yn = 'N'::bpchar));

CREATE UNIQUE INDEX uq_inventory_transaction_request ON inventory_transaction USING btree (project_id, request_id) WHERE (request_id IS NOT NULL);

CREATE UNIQUE INDEX uq_inventory_transaction_single_reversal ON inventory_transaction USING btree (reference_id) WHERE ((transaction_type)::text = 'reversal'::text);

CREATE UNIQUE INDEX uq_item_project_barcode_active ON item USING btree (project_id, barcode) WHERE ((deleted_yn = 'N'::bpchar) AND (barcode IS NOT NULL));

CREATE UNIQUE INDEX uq_item_project_code_active ON item USING btree (project_id, item_code) WHERE (deleted_yn = 'N'::bpchar);

CREATE UNIQUE INDEX uq_lot_master_project_lot_no ON lot_master USING btree (project_id, lot_no);

CREATE UNIQUE INDEX uq_nonconformity_no ON nonconformity USING btree (project_id, ncr_no);

CREATE UNIQUE INDEX uq_opportunity_sales_order ON opportunity USING btree (sales_order_id) WHERE (sales_order_id IS NOT NULL);

CREATE UNIQUE INDEX uq_partner_code ON partner USING btree (project_id, lower((partner_code)::text)) WHERE (partner_code IS NOT NULL);

CREATE UNIQUE INDEX uq_partner_name ON partner USING btree (project_id, lower((partner_name)::text));

CREATE UNIQUE INDEX uq_purchase_credit_note_supplier_number ON purchase_credit_note USING btree (invoice_id, lower((supplier_credit_number)::text)) WHERE (((status)::text = 'recorded'::text) AND (supplier_credit_number IS NOT NULL));

CREATE UNIQUE INDEX uq_purchase_invoice_supplier_number ON purchase_invoice USING btree (project_id, partner_id, lower((supplier_invoice_number)::text)) WHERE (((status)::text = 'recorded'::text) AND (supplier_invoice_number IS NOT NULL));

CREATE UNIQUE INDEX uq_storage_location_code ON storage_location USING btree (project_id, lower((location_code)::text)) WHERE (deleted_yn = 'N'::bpchar);

CREATE UNIQUE INDEX uq_warehouse_task_no ON warehouse_task USING btree (project_id, task_no);

CREATE UNIQUE INDEX ux_unit_master_unit_code ON unit_master USING btree (lower((unit_code)::text));

ALTER TABLE ONLY accounting_profile
    ADD CONSTRAINT accounting_profile_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY bank_depositor_memory
    ADD CONSTRAINT bank_depositor_memory_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY bank_payee_memory
    ADD CONSTRAINT bank_payee_memory_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY billing_period_close
    ADD CONSTRAINT billing_period_close_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY billing_profile
    ADD CONSTRAINT billing_profile_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY bom_effectivity_change
    ADD CONSTRAINT bom_effectivity_change_bom_id_fkey FOREIGN KEY (bom_id) REFERENCES bom_header(bom_id);

ALTER TABLE ONLY collection_contact
    ADD CONSTRAINT collection_contact_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY company_expense
    ADD CONSTRAINT company_expense_expense_plan_id_fkey FOREIGN KEY (expense_plan_id) REFERENCES expense_plan(expense_plan_id);

ALTER TABLE ONLY company_expense
    ADD CONSTRAINT company_expense_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY credited_return
    ADD CONSTRAINT credited_return_credit_note_id_fkey FOREIGN KEY (credit_note_id) REFERENCES sales_credit_note(credit_note_id);

ALTER TABLE ONLY credited_return
    ADD CONSTRAINT credited_return_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY customer_item_code
    ADD CONSTRAINT customer_item_code_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY customer_payment
    ADD CONSTRAINT customer_payment_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY customer_refund
    ADD CONSTRAINT customer_refund_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES customer_payment(payment_id);

ALTER TABLE ONLY customer_refund
    ADD CONSTRAINT customer_refund_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY expense_plan
    ADD CONSTRAINT expense_plan_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY inspection_standard
    ADD CONSTRAINT fk_inspection_standard_item FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY inspection_standard
    ADD CONSTRAINT fk_inspection_standard_project FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY item_cost_history
    ADD CONSTRAINT fk_item_cost_history_item FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY item_cost_history
    ADD CONSTRAINT fk_item_cost_history_project FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY nonconformity
    ADD CONSTRAINT fk_nonconformity_item FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY nonconformity
    ADD CONSTRAINT fk_nonconformity_lot FOREIGN KEY (lot_id) REFERENCES lot_master(lot_id);

ALTER TABLE ONLY nonconformity
    ADD CONSTRAINT fk_nonconformity_project FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY nonconformity
    ADD CONSTRAINT fk_nonconformity_run FOREIGN KEY (production_run_id) REFERENCES production_run(production_run_id);

ALTER TABLE ONLY place_safety_stock
    ADD CONSTRAINT fk_place_safety_stock_location FOREIGN KEY (location_id) REFERENCES storage_location(location_id);

ALTER TABLE ONLY quality_inspection
    ADD CONSTRAINT fk_quality_inspection_standard FOREIGN KEY (standard_id) REFERENCES inspection_standard(standard_id);

ALTER TABLE ONLY stock_allocation
    ADD CONSTRAINT fk_stock_allocation_inventory FOREIGN KEY (inventory_id) REFERENCES inventory(inventory_id);

ALTER TABLE ONLY stock_allocation
    ADD CONSTRAINT fk_stock_allocation_item FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY stock_allocation
    ADD CONSTRAINT fk_stock_allocation_lot FOREIGN KEY (lot_id) REFERENCES lot_master(lot_id);

ALTER TABLE ONLY stock_allocation
    ADD CONSTRAINT fk_stock_allocation_project FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY stock_allocation
    ADD CONSTRAINT fk_stock_allocation_work_order FOREIGN KEY (work_order_id) REFERENCES work_order(work_order_id);

ALTER TABLE ONLY storage_location
    ADD CONSTRAINT fk_storage_location_parent FOREIGN KEY (parent_location_id) REFERENCES storage_location(location_id);

ALTER TABLE ONLY storage_location
    ADD CONSTRAINT fk_storage_location_project FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY warehouse_task
    ADD CONSTRAINT fk_warehouse_task_inventory FOREIGN KEY (inventory_id) REFERENCES inventory(inventory_id);

ALTER TABLE ONLY warehouse_task
    ADD CONSTRAINT fk_warehouse_task_item FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY warehouse_task
    ADD CONSTRAINT fk_warehouse_task_lot FOREIGN KEY (lot_id) REFERENCES lot_master(lot_id);

ALTER TABLE ONLY warehouse_task
    ADD CONSTRAINT fk_warehouse_task_project FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY warehouse_task
    ADD CONSTRAINT fk_warehouse_task_work_order FOREIGN KEY (work_order_id) REFERENCES work_order(work_order_id);

ALTER TABLE ONLY inventory_count_plan_line
    ADD CONSTRAINT inventory_count_plan_line_inventory_id_fkey FOREIGN KEY (inventory_id) REFERENCES inventory(inventory_id);

ALTER TABLE ONLY inventory_count_plan_line
    ADD CONSTRAINT inventory_count_plan_line_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES inventory_count_plan(plan_id);

ALTER TABLE ONLY inventory_count_plan
    ADD CONSTRAINT inventory_count_plan_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY invoiced_receipt
    ADD CONSTRAINT invoiced_receipt_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES purchase_invoice(invoice_id);

ALTER TABLE ONLY invoiced_receipt
    ADD CONSTRAINT invoiced_receipt_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY invoiced_shipment
    ADD CONSTRAINT invoiced_shipment_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES sales_invoice(invoice_id);

ALTER TABLE ONLY invoiced_shipment
    ADD CONSTRAINT invoiced_shipment_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY item_disposal_cost_history
    ADD CONSTRAINT item_disposal_cost_history_item_id_fkey FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY item_disposal_cost_history
    ADD CONSTRAINT item_disposal_cost_history_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY item_disposal_cost
    ADD CONSTRAINT item_disposal_cost_item_id_fkey FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY item_setup_attributes
    ADD CONSTRAINT item_setup_attributes_item_id_fkey FOREIGN KEY (item_id) REFERENCES item(item_id);

ALTER TABLE ONLY lot_status_event
    ADD CONSTRAINT lot_status_event_lot_id_fkey FOREIGN KEY (lot_id) REFERENCES lot_master(lot_id);

ALTER TABLE ONLY opportunity
    ADD CONSTRAINT opportunity_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY outbox_delivery
    ADD CONSTRAINT outbox_delivery_event_id_fkey FOREIGN KEY (event_id) REFERENCES outbox_event(event_id);

ALTER TABLE ONLY partner
    ADD CONSTRAINT partner_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY payment_allocation
    ADD CONSTRAINT payment_allocation_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES sales_invoice(invoice_id);

ALTER TABLE ONLY payment_allocation
    ADD CONSTRAINT payment_allocation_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES customer_payment(payment_id);

ALTER TABLE ONLY payment_allocation
    ADD CONSTRAINT payment_allocation_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY payment_release
    ADD CONSTRAINT payment_release_credit_note_id_fkey FOREIGN KEY (credit_note_id) REFERENCES sales_credit_note(credit_note_id);

ALTER TABLE ONLY payment_release
    ADD CONSTRAINT payment_release_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES sales_invoice(invoice_id);

ALTER TABLE ONLY payment_release
    ADD CONSTRAINT payment_release_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES customer_payment(payment_id);

ALTER TABLE ONLY payment_release
    ADD CONSTRAINT payment_release_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY project_edition
    ADD CONSTRAINT project_edition_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY project_product_move
    ADD CONSTRAINT project_product_move_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY purchase_approval_step
    ADD CONSTRAINT purchase_approval_step_project_id_fkey FOREIGN KEY (project_id) REFERENCES purchase_setting(project_id);

ALTER TABLE ONLY purchase_cost_share
    ADD CONSTRAINT purchase_cost_share_cost_id_fkey FOREIGN KEY (cost_id) REFERENCES purchase_cost(cost_id);

ALTER TABLE ONLY purchase_cost_share
    ADD CONSTRAINT purchase_cost_share_receipt_id_fkey FOREIGN KEY (receipt_id) REFERENCES purchase_receipt(receipt_id);

ALTER TABLE ONLY purchase_credit_change
    ADD CONSTRAINT purchase_credit_change_purchase_order_id_fkey FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(purchase_order_id);

ALTER TABLE ONLY purchase_credit_change
    ADD CONSTRAINT purchase_credit_change_return_id_fkey FOREIGN KEY (return_id) REFERENCES purchase_credit(return_id);

ALTER TABLE ONLY purchase_credit_note_credit
    ADD CONSTRAINT purchase_credit_note_credit_credit_note_id_fkey FOREIGN KEY (credit_note_id) REFERENCES purchase_credit_note(credit_note_id);

ALTER TABLE ONLY purchase_credit_note_credit
    ADD CONSTRAINT purchase_credit_note_credit_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY purchase_credit_note
    ADD CONSTRAINT purchase_credit_note_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES purchase_invoice(invoice_id);

ALTER TABLE ONLY purchase_credit_note_line
    ADD CONSTRAINT purchase_credit_note_line_credit_note_id_fkey FOREIGN KEY (credit_note_id) REFERENCES purchase_credit_note(credit_note_id);

ALTER TABLE ONLY purchase_credit_note_line
    ADD CONSTRAINT purchase_credit_note_line_invoice_line_id_fkey FOREIGN KEY (invoice_line_id) REFERENCES purchase_invoice_line(line_id);

ALTER TABLE ONLY purchase_credit_note
    ADD CONSTRAINT purchase_credit_note_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY purchase_credit
    ADD CONSTRAINT purchase_credit_purchase_order_id_fkey FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(purchase_order_id);

ALTER TABLE ONLY purchase_credit
    ADD CONSTRAINT purchase_credit_return_id_fkey FOREIGN KEY (return_id) REFERENCES purchase_return(return_id);

ALTER TABLE ONLY purchase_invoice_line
    ADD CONSTRAINT purchase_invoice_line_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES purchase_invoice(invoice_id);

ALTER TABLE ONLY purchase_invoice
    ADD CONSTRAINT purchase_invoice_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY purchase_order_approval
    ADD CONSTRAINT purchase_order_approval_purchase_order_id_fkey FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(purchase_order_id);

ALTER TABLE ONLY purchase_order_date_change
    ADD CONSTRAINT purchase_order_date_change_line_id_fkey FOREIGN KEY (line_id) REFERENCES purchase_order_line(line_id);

ALTER TABLE ONLY purchase_order_date_change
    ADD CONSTRAINT purchase_order_date_change_purchase_order_id_fkey FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(purchase_order_id);

ALTER TABLE ONLY purchase_order_line
    ADD CONSTRAINT purchase_order_line_purchase_order_id_fkey FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(purchase_order_id);

ALTER TABLE ONLY purchase_receipt
    ADD CONSTRAINT purchase_receipt_line_id_fkey FOREIGN KEY (line_id) REFERENCES purchase_order_line(line_id);

ALTER TABLE ONLY purchase_receipt
    ADD CONSTRAINT purchase_receipt_purchase_order_id_fkey FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(purchase_order_id);

ALTER TABLE ONLY purchase_return
    ADD CONSTRAINT purchase_return_line_id_fkey FOREIGN KEY (line_id) REFERENCES purchase_order_line(line_id);

ALTER TABLE ONLY purchase_return
    ADD CONSTRAINT purchase_return_purchase_order_id_fkey FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(purchase_order_id);

ALTER TABLE ONLY sales_credit_note_allowance
    ADD CONSTRAINT sales_credit_note_allowance_credit_note_id_fkey FOREIGN KEY (credit_note_id) REFERENCES sales_credit_note(credit_note_id);

ALTER TABLE ONLY sales_credit_note_allowance
    ADD CONSTRAINT sales_credit_note_allowance_invoice_line_id_fkey FOREIGN KEY (invoice_line_id) REFERENCES sales_invoice_line(line_id);

ALTER TABLE ONLY sales_credit_note
    ADD CONSTRAINT sales_credit_note_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES sales_invoice(invoice_id);

ALTER TABLE ONLY sales_credit_note_line
    ADD CONSTRAINT sales_credit_note_line_credit_note_id_fkey FOREIGN KEY (credit_note_id) REFERENCES sales_credit_note(credit_note_id);

ALTER TABLE ONLY sales_credit_note
    ADD CONSTRAINT sales_credit_note_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_invoice_line
    ADD CONSTRAINT sales_invoice_line_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES sales_invoice(invoice_id);

ALTER TABLE ONLY sales_invoice
    ADD CONSTRAINT sales_invoice_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_order_date_change
    ADD CONSTRAINT sales_order_date_change_line_id_fkey FOREIGN KEY (line_id) REFERENCES sales_order_line(line_id);

ALTER TABLE ONLY sales_order_date_change
    ADD CONSTRAINT sales_order_date_change_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_order_date_change
    ADD CONSTRAINT sales_order_date_change_sales_order_id_fkey FOREIGN KEY (sales_order_id) REFERENCES sales_order(sales_order_id);

ALTER TABLE ONLY sales_order_line
    ADD CONSTRAINT sales_order_line_sales_order_id_fkey FOREIGN KEY (sales_order_id) REFERENCES sales_order(sales_order_id);

ALTER TABLE ONLY sales_order
    ADD CONSTRAINT sales_order_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_order_purchase
    ADD CONSTRAINT sales_order_purchase_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_order_purchase
    ADD CONSTRAINT sales_order_purchase_sales_order_id_fkey FOREIGN KEY (sales_order_id) REFERENCES sales_order(sales_order_id);

ALTER TABLE ONLY sales_order_reservation
    ADD CONSTRAINT sales_order_reservation_order_line_id_fkey FOREIGN KEY (order_line_id) REFERENCES sales_order_line(line_id);

ALTER TABLE ONLY sales_order_reservation
    ADD CONSTRAINT sales_order_reservation_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_order_reservation_request
    ADD CONSTRAINT sales_order_reservation_request_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_order_reservation_request
    ADD CONSTRAINT sales_order_reservation_request_sales_order_id_fkey FOREIGN KEY (sales_order_id) REFERENCES sales_order(sales_order_id);

ALTER TABLE ONLY sales_order_reservation
    ADD CONSTRAINT sales_order_reservation_sales_order_id_fkey FOREIGN KEY (sales_order_id) REFERENCES sales_order(sales_order_id);

ALTER TABLE ONLY sales_price
    ADD CONSTRAINT sales_price_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_price_tier
    ADD CONSTRAINT sales_price_tier_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT sales_return_order_line_id_fkey FOREIGN KEY (order_line_id) REFERENCES sales_order_line(line_id);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT sales_return_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT sales_return_sales_order_id_fkey FOREIGN KEY (sales_order_id) REFERENCES sales_order(sales_order_id);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT sales_return_shipment_id_fkey FOREIGN KEY (shipment_id) REFERENCES sales_shipment(shipment_id);

ALTER TABLE ONLY sales_return
    ADD CONSTRAINT sales_return_shipment_line_id_fkey FOREIGN KEY (shipment_line_id) REFERENCES sales_shipment_line(line_id);

ALTER TABLE ONLY sales_shipment_line
    ADD CONSTRAINT sales_shipment_line_order_line_id_fkey FOREIGN KEY (order_line_id) REFERENCES sales_order_line(line_id);

ALTER TABLE ONLY sales_shipment_line
    ADD CONSTRAINT sales_shipment_line_reservation_id_fkey FOREIGN KEY (reservation_id) REFERENCES sales_order_reservation(reservation_id);

ALTER TABLE ONLY sales_shipment_line
    ADD CONSTRAINT sales_shipment_line_shipment_id_fkey FOREIGN KEY (shipment_id) REFERENCES sales_shipment(shipment_id);

ALTER TABLE ONLY sales_shipment
    ADD CONSTRAINT sales_shipment_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY sales_shipment
    ADD CONSTRAINT sales_shipment_sales_order_id_fkey FOREIGN KEY (sales_order_id) REFERENCES sales_order(sales_order_id);

ALTER TABLE ONLY sales_write_off
    ADD CONSTRAINT sales_write_off_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES sales_invoice(invoice_id);

ALTER TABLE ONLY sales_write_off
    ADD CONSTRAINT sales_write_off_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY supplier_item
    ADD CONSTRAINT supplier_item_supplier_id_fkey FOREIGN KEY (supplier_id) REFERENCES supplier(supplier_id);

ALTER TABLE ONLY supplier_payment_allocation
    ADD CONSTRAINT supplier_payment_allocation_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES purchase_invoice(invoice_id);

ALTER TABLE ONLY supplier_payment_allocation
    ADD CONSTRAINT supplier_payment_allocation_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES supplier_payment(payment_id);

ALTER TABLE ONLY supplier_payment_allocation
    ADD CONSTRAINT supplier_payment_allocation_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY supplier_payment_credit
    ADD CONSTRAINT supplier_payment_credit_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES supplier_payment(payment_id);

ALTER TABLE ONLY supplier_payment_credit
    ADD CONSTRAINT supplier_payment_credit_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY supplier_payment
    ADD CONSTRAINT supplier_payment_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY supplier_payment_release
    ADD CONSTRAINT supplier_payment_release_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES purchase_invoice(invoice_id);

ALTER TABLE ONLY supplier_payment_release
    ADD CONSTRAINT supplier_payment_release_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES supplier_payment(payment_id);

ALTER TABLE ONLY supplier_payment_release
    ADD CONSTRAINT supplier_payment_release_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY supplier_refund
    ADD CONSTRAINT supplier_refund_payment_id_fkey FOREIGN KEY (payment_id) REFERENCES supplier_payment(payment_id);

ALTER TABLE ONLY supplier_refund
    ADD CONSTRAINT supplier_refund_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY unbilled_receipt_close
    ADD CONSTRAINT unbilled_receipt_close_project_id_fkey FOREIGN KEY (project_id) REFERENCES project(project_id);

ALTER TABLE ONLY warehouse_task
    ADD CONSTRAINT warehouse_task_allocation_id_fkey FOREIGN KEY (allocation_id) REFERENCES stock_allocation(allocation_id);
