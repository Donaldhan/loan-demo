CREATE TABLE outbox_event (
    id VARCHAR(64) PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    payload VARCHAR(4000) NOT NULL,
    status VARCHAR(16) NOT NULL,
    retry_count INT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    published_at TIMESTAMP
);

CREATE TABLE processed_message (
    id VARCHAR(160) PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL,
    consumer VARCHAR(64) NOT NULL,
    processed_at TIMESTAMP NOT NULL
);

CREATE TABLE audit_log (
    id VARCHAR(64) PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    aggregate_type VARCHAR(64),
    aggregate_id VARCHAR(64),
    payload VARCHAR(4000),
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE customer (
    id VARCHAR(64) PRIMARY KEY,
    customer_no VARCHAR(32) NOT NULL,
    full_name VARCHAR(128) NOT NULL,
    mobile VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_customer_no UNIQUE (customer_no)
);

CREATE TABLE kyc_record (
    id VARCHAR(64) PRIMARY KEY,
    customer_id VARCHAR(64) NOT NULL,
    id_type VARCHAR(32) NOT NULL,
    id_number_masked VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    submitted_at TIMESTAMP NOT NULL,
    verified_at TIMESTAMP
);
CREATE INDEX idx_kyc_customer ON kyc_record (customer_id);

CREATE TABLE risk_assessment (
    id VARCHAR(64) PRIMARY KEY,
    customer_id VARCHAR(64) NOT NULL,
    requested_amount_minor BIGINT NOT NULL,
    term_months INT NOT NULL,
    score INT NOT NULL,
    decision VARCHAR(16) NOT NULL,
    reason VARCHAR(255),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_risk_customer ON risk_assessment (customer_id);

CREATE TABLE credit_account (
    id VARCHAR(64) PRIMARY KEY,
    customer_id VARCHAR(64) NOT NULL,
    credit_limit_minor BIGINT NOT NULL,
    available_minor BIGINT NOT NULL,
    frozen_minor BIGINT NOT NULL,
    used_minor BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL,
    status VARCHAR(16) NOT NULL,
    version BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_credit_customer UNIQUE (customer_id)
);

CREATE TABLE credit_operation (
    id VARCHAR(64) PRIMARY KEY,
    operation_no VARCHAR(64) NOT NULL,
    account_id VARCHAR(64) NOT NULL,
    operation_type VARCHAR(24) NOT NULL,
    amount_minor BIGINT NOT NULL,
    biz_type VARCHAR(24) NOT NULL,
    biz_id VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_credit_operation_no UNIQUE (operation_no),
    CONSTRAINT uk_credit_operation_biz UNIQUE (biz_type, biz_id, operation_type)
);
CREATE INDEX idx_credit_operation_account ON credit_operation (account_id);

CREATE TABLE loan_application (
    id VARCHAR(64) PRIMARY KEY,
    loan_id VARCHAR(64) NOT NULL,
    customer_id VARCHAR(64) NOT NULL,
    requested_amount_minor BIGINT NOT NULL,
    term_months INT NOT NULL,
    purpose VARCHAR(255),
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_loan_application_customer ON loan_application (customer_id);

CREATE TABLE loan (
    id VARCHAR(64) PRIMARY KEY,
    loan_no VARCHAR(32) NOT NULL,
    customer_id VARCHAR(64) NOT NULL,
    credit_account_id VARCHAR(64) NOT NULL,
    principal_minor BIGINT NOT NULL,
    annual_rate DECIMAL(9, 6) NOT NULL,
    term_months INT NOT NULL,
    currency VARCHAR(8) NOT NULL,
    repayment_method VARCHAR(24) NOT NULL,
    outstanding_principal_minor BIGINT NOT NULL,
    accrued_interest_minor BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    overdue_days INT NOT NULL,
    version BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_loan_no UNIQUE (loan_no)
);
CREATE INDEX idx_loan_customer ON loan (customer_id);

CREATE TABLE repayment_schedule (
    id VARCHAR(64) PRIMARY KEY,
    loan_id VARCHAR(64) NOT NULL,
    installment_no INT NOT NULL,
    due_date DATE NOT NULL,
    principal_due_minor BIGINT NOT NULL,
    interest_due_minor BIGINT NOT NULL,
    fee_due_minor BIGINT NOT NULL,
    principal_paid_minor BIGINT NOT NULL,
    interest_paid_minor BIGINT NOT NULL,
    fee_paid_minor BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL
);
CREATE INDEX idx_schedule_loan ON repayment_schedule (loan_id);

CREATE TABLE contract (
    id VARCHAR(64) PRIMARY KEY,
    contract_no VARCHAR(32) NOT NULL,
    loan_id VARCHAR(64) NOT NULL,
    customer_id VARCHAR(64) NOT NULL,
    contract_version INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    signed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_contract_no UNIQUE (contract_no)
);
CREATE INDEX idx_contract_loan ON contract (loan_id);

CREATE TABLE payment_order (
    id VARCHAR(64) PRIMARY KEY,
    payment_no VARCHAR(32) NOT NULL,
    biz_type VARCHAR(16) NOT NULL,
    biz_id VARCHAR(64) NOT NULL,
    loan_id VARCHAR(64),
    customer_id VARCHAR(64) NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL,
    payment_channel VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL,
    channel_trade_no VARCHAR(64),
    failure_reason VARCHAR(255),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT uk_payment_no UNIQUE (payment_no),
    CONSTRAINT uk_payment_biz UNIQUE (biz_type, biz_id)
);
CREATE INDEX idx_payment_customer ON payment_order (customer_id);

CREATE TABLE channel_statement (
    id VARCHAR(64) PRIMARY KEY,
    channel_trade_no VARCHAR(64) NOT NULL,
    payment_no VARCHAR(32) NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL,
    status VARCHAR(16) NOT NULL,
    settled_at TIMESTAMP NOT NULL,
    business_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_statement_trade_no UNIQUE (channel_trade_no)
);
CREATE INDEX idx_statement_payment ON channel_statement (payment_no);

CREATE TABLE interest_accrual (
    id VARCHAR(64) PRIMARY KEY,
    loan_id VARCHAR(64) NOT NULL,
    accrual_date DATE NOT NULL,
    principal_base_minor BIGINT NOT NULL,
    annual_rate DECIMAL(9, 6) NOT NULL,
    interest_minor BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_accrual_loan_date UNIQUE (loan_id, accrual_date)
);
CREATE INDEX idx_accrual_loan ON interest_accrual (loan_id);

CREATE TABLE repayment (
    id VARCHAR(64) PRIMARY KEY,
    repayment_no VARCHAR(32) NOT NULL,
    loan_id VARCHAR(64) NOT NULL,
    customer_id VARCHAR(64) NOT NULL,
    payment_order_id VARCHAR(64) NOT NULL,
    amount_minor BIGINT NOT NULL,
    principal_minor BIGINT NOT NULL,
    interest_minor BIGINT NOT NULL,
    fee_minor BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_repayment_no UNIQUE (repayment_no),
    CONSTRAINT uk_repayment_payment UNIQUE (payment_order_id)
);
CREATE INDEX idx_repayment_loan ON repayment (loan_id);

CREATE TABLE repayment_allocation (
    id VARCHAR(64) PRIMARY KEY,
    repayment_id VARCHAR(64) NOT NULL,
    component VARCHAR(16) NOT NULL,
    amount_minor BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_allocation_repayment ON repayment_allocation (repayment_id);

CREATE TABLE ledger_account (
    id VARCHAR(64) PRIMARY KEY,
    account_code VARCHAR(48) NOT NULL,
    account_name VARCHAR(64) NOT NULL,
    account_type VARCHAR(16) NOT NULL,
    normal_side VARCHAR(8) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    owner_type VARCHAR(16) NOT NULL,
    owner_id VARCHAR(64) NOT NULL,
    loan_id VARCHAR(64),
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_ledger_account UNIQUE (account_code, owner_type, owner_id, currency)
);
CREATE INDEX idx_ledger_account_loan ON ledger_account (loan_id);

CREATE TABLE ledger_account_balance (
    id VARCHAR(64) PRIMARY KEY,
    account_id VARCHAR(64) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    debit_total_minor BIGINT NOT NULL,
    credit_total_minor BIGINT NOT NULL,
    balance_minor BIGINT NOT NULL,
    version BIGINT NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_balance_account UNIQUE (account_id)
);

CREATE TABLE gl_control_balance (
    id VARCHAR(64) PRIMARY KEY,
    account_code VARCHAR(48) NOT NULL,
    account_type VARCHAR(16) NOT NULL,
    normal_side VARCHAR(8) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    debit_total_minor BIGINT NOT NULL,
    credit_total_minor BIGINT NOT NULL,
    balance_minor BIGINT NOT NULL,
    version BIGINT NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_gl_control UNIQUE (account_code, currency)
);

CREATE TABLE ledger_transaction (
    id VARCHAR(64) PRIMARY KEY,
    transaction_no VARCHAR(32) NOT NULL,
    business_type VARCHAR(32) NOT NULL,
    business_id VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(160) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    status VARCHAR(16) NOT NULL,
    effective_at TIMESTAMP NOT NULL,
    reversal_of_transaction_id VARCHAR(64),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_ledger_tx_no UNIQUE (transaction_no),
    CONSTRAINT uk_ledger_tx_idempotency UNIQUE (idempotency_key)
);
CREATE INDEX idx_ledger_tx_business ON ledger_transaction (business_type, business_id);

CREATE TABLE ledger_entry (
    id VARCHAR(64) PRIMARY KEY,
    transaction_id VARCHAR(64) NOT NULL,
    account_id VARCHAR(64) NOT NULL,
    direction VARCHAR(8) NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL,
    customer_id VARCHAR(64),
    loan_id VARCHAR(64),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_entry_tx ON ledger_entry (transaction_id);
CREATE INDEX idx_entry_account ON ledger_entry (account_id);

CREATE TABLE collection_case (
    id VARCHAR(64) PRIMARY KEY,
    loan_id VARCHAR(64) NOT NULL,
    customer_id VARCHAR(64) NOT NULL,
    overdue_days INT NOT NULL,
    overdue_amount_minor BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_collection_loan UNIQUE (loan_id)
);

CREATE TABLE reconciliation_task (
    id VARCHAR(64) PRIMARY KEY,
    task_no VARCHAR(32) NOT NULL,
    reconciliation_type VARCHAR(32) NOT NULL,
    business_date DATE NOT NULL,
    currency VARCHAR(8) NOT NULL,
    source_system VARCHAR(32) NOT NULL,
    target_system VARCHAR(32) NOT NULL,
    status VARCHAR(24) NOT NULL,
    total_count INT NOT NULL,
    matched_count INT NOT NULL,
    unmatched_count INT NOT NULL,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    CONSTRAINT uk_reconciliation_task_no UNIQUE (task_no)
);

CREATE TABLE reconciliation_record (
    id VARCHAR(64) PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL,
    side VARCHAR(8) NOT NULL,
    business_key VARCHAR(96) NOT NULL,
    business_id VARCHAR(64) NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL,
    transaction_status VARCHAR(24) NOT NULL,
    transaction_time TIMESTAMP NOT NULL,
    source_data VARCHAR(4000)
);
CREATE INDEX idx_reconciliation_record_task ON reconciliation_record (task_id);

CREATE TABLE reconciliation_diff (
    id VARCHAR(64) PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL,
    business_id VARCHAR(96) NOT NULL,
    diff_type VARCHAR(32) NOT NULL,
    source_amount_minor BIGINT,
    target_amount_minor BIGINT,
    source_status VARCHAR(24),
    target_status VARCHAR(24),
    diff_status VARCHAR(24) NOT NULL,
    resolution_type VARCHAR(32),
    resolution_reference VARCHAR(96),
    created_at TIMESTAMP NOT NULL,
    resolved_at TIMESTAMP
);
CREATE INDEX idx_reconciliation_diff_task ON reconciliation_diff (task_id);

CREATE TABLE reconciliation_resolution (
    id VARCHAR(64) PRIMARY KEY,
    diff_id VARCHAR(64) NOT NULL,
    resolution_type VARCHAR(32) NOT NULL,
    operated_by VARCHAR(64) NOT NULL,
    before_data VARCHAR(4000),
    after_data VARCHAR(4000),
    reason VARCHAR(500),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_resolution_diff ON reconciliation_resolution (diff_id);
