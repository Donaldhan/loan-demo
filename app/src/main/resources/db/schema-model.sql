-- ============================================================================
-- 消费信贷系统 - 数据模型 SQL 与字段注释（参考文档，不参与 Flyway 自动迁移）
-- ----------------------------------------------------------------------------
-- 说明：
--   1. 实际建表脚本为 db/migration/V1__init.sql，本文件与其保持一致并补充注释；
--   2. 兼容 H2（MODE=MySQL）与 MySQL 8；
--   3. 所有金额字段以最小货币单位存储（PHP 为 centavos，1 PHP = 100），
--      避免浮点精度问题；
--   4. 所有 TIMESTAMP 以 UTC 存储，业务日期按 Asia/Manila（UTC+8）计算；
--   5. 状态类字段均为 VARCHAR，取值范围见列注释，Java 侧以枚举映射。
-- ============================================================================


-- ============================================================================
-- 一、平台基础设施
-- ============================================================================

-- Outbox 事件表：与业务数据在同一个本地事务写入，随后由 Poller 异步投递
CREATE TABLE outbox_event (
    id              VARCHAR(64)  PRIMARY KEY,                  -- 主键，UUID
    aggregate_type  VARCHAR(64)  NOT NULL,                     -- 聚合类型：LOAN / PAYMENT / REPAYMENT ...
    aggregate_id    VARCHAR(64)  NOT NULL,                     -- 聚合根 ID（如 loan_id、payment_no）
    event_type      VARCHAR(64)  NOT NULL,                     -- 事件类型：LOAN_DISBURSED / LOAN_REPAYMENT_RECEIVED ...
    payload         VARCHAR(4000) NOT NULL,                    -- 事件 JSON 报文
    status          VARCHAR(16)  NOT NULL,                     -- NEW / PUBLISHED / FAILED
    retry_count     INT          NOT NULL,                     -- 投递重试次数
    created_at      TIMESTAMP    NOT NULL,                     -- 事件创建时间（UTC）
    published_at    TIMESTAMP                                  -- 成功投递时间（UTC）
);

-- 消费幂等登记表：event_id + consumer 唯一，数据库唯一约束兜底重复消费
CREATE TABLE processed_message (
    id              VARCHAR(160) PRIMARY KEY,                  -- 主键，格式 eventId:consumer
    event_id        VARCHAR(64)  NOT NULL,                     -- 对应 outbox_event.id
    consumer        VARCHAR(64)  NOT NULL,                     -- 消费者名称（Handler 简单类名）
    processed_at    TIMESTAMP    NOT NULL                      -- 消费完成时间（UTC）
);

-- 审计日志表：订阅领域事件后落库，用于审计与追溯
CREATE TABLE audit_log (
    id              VARCHAR(64)  PRIMARY KEY,                  -- 主键，UUID
    event_id        VARCHAR(64)  NOT NULL,                     -- 对应 outbox_event.id
    event_type      VARCHAR(64)  NOT NULL,                     -- 事件类型
    aggregate_type  VARCHAR(64),                               -- 聚合类型
    aggregate_id    VARCHAR(64),                               -- 聚合根 ID
    payload         VARCHAR(4000),                             -- 事件报文快照
    created_at      TIMESTAMP    NOT NULL                      -- 记录时间（UTC）
);


-- ============================================================================
-- 二、用户与风控
-- ============================================================================

-- 客户表
CREATE TABLE customer (
    id              VARCHAR(64)  PRIMARY KEY,                  -- 主键，UUID
    customer_no     VARCHAR(32)  NOT NULL,                     -- 业务客户号，格式 CUST-yyyyMMddHHmmss-xxxxxx
    full_name       VARCHAR(128) NOT NULL,                     -- 客户姓名
    mobile          VARCHAR(32)  NOT NULL,                     -- 手机号
    status          VARCHAR(16)  NOT NULL,                     -- ACTIVE / BLOCKED
    created_at      TIMESTAMP    NOT NULL,                     -- 创建时间（UTC）
    CONSTRAINT uk_customer_no UNIQUE (customer_no)
);

-- KYC 认证记录表
CREATE TABLE kyc_record (
    id                VARCHAR(64) PRIMARY KEY,        -- 主键，UUID
    customer_id       VARCHAR(64) NOT NULL,                    -- 客户 ID
    id_type           VARCHAR(32) NOT NULL,                    -- 证件类型：PASSPORT / ID_CARD ...
    id_number_masked  VARCHAR(64) NOT NULL,                    -- 脱敏证件号（仅保留后 4 位）
    status            VARCHAR(16) NOT NULL,                    -- PENDING / VERIFIED / REJECTED
    submitted_at      TIMESTAMP   NOT NULL,                    -- 提交时间（UTC）
    verified_at       TIMESTAMP                                -- 认证通过时间（UTC）
);
CREATE INDEX idx_kyc_customer ON kyc_record (customer_id);

-- 风控评估结果表
CREATE TABLE risk_assessment (
    id                      VARCHAR(64) PRIMARY KEY,  -- 主键，UUID
    customer_id             VARCHAR(64) NOT NULL,              -- 客户 ID
    requested_amount_minor  BIGINT      NOT NULL,              -- 申请金额（最小货币单位）
    term_months             INT         NOT NULL,              -- 申请期限（月）
    score                   INT         NOT NULL,              -- 信用评分
    decision                VARCHAR(16) NOT NULL,              -- APPROVE / REJECT / REVIEW
    reason                  VARCHAR(255),                      -- 决策原因
    created_at              TIMESTAMP   NOT NULL               -- 评估时间（UTC）
);
CREATE INDEX idx_risk_customer ON risk_assessment (customer_id);


-- ============================================================================
-- 三、授信
-- ============================================================================

-- 授信账户表：available = credit_limit - frozen - used
CREATE TABLE credit_account (
    id                  VARCHAR(64) PRIMARY KEY,      -- 主键，UUID
    customer_id         VARCHAR(64) NOT NULL,                  -- 客户 ID
    credit_limit_minor  BIGINT      NOT NULL,                  -- 总授信额度（最小货币单位）
    available_minor     BIGINT      NOT NULL,                  -- 可用额度
    frozen_minor        BIGINT      NOT NULL,                  -- 已冻结额度（放款处理中）
    used_minor          BIGINT      NOT NULL,                  -- 已使用额度（放款成功未还本金）
    currency            VARCHAR(8)  NOT NULL,                  -- 币种，如 PHP
    status              VARCHAR(16) NOT NULL,                  -- ACTIVE / FROZEN / CLOSED
    version             BIGINT      NOT NULL,                  -- 乐观版本号，每次额度变更 +1
    created_at          TIMESTAMP   NOT NULL,                  -- 创建时间（UTC）
    updated_at          TIMESTAMP   NOT NULL,                  -- 更新时间（UTC）
    CONSTRAINT uk_credit_customer UNIQUE (customer_id)
);

-- 额度变更流水表：同一业务 + 操作类型唯一，用于幂等与审计
CREATE TABLE credit_operation (
    id              VARCHAR(64) PRIMARY KEY,          -- 主键，UUID
    operation_no    VARCHAR(64) NOT NULL,                      -- 额度流水号，格式 COP-yyyyMMddHHmmss-xxxxxx
    account_id      VARCHAR(64) NOT NULL,                      -- 授信账户 ID
    operation_type  VARCHAR(24) NOT NULL,                      -- FREEZE / RELEASE / CONSUME / REPAY_RELEASE
    amount_minor    BIGINT      NOT NULL,                      -- 变更金额（最小货币单位）
    biz_type        VARCHAR(24) NOT NULL,                      -- 业务类型：LOAN / REPAYMENT
    biz_id          VARCHAR(64) NOT NULL,                      -- 业务 ID（如 loan_id、repayment_id）
    status          VARCHAR(16) NOT NULL,                      -- SUCCESS
    created_at      TIMESTAMP   NOT NULL,                      -- 创建时间（UTC）
    CONSTRAINT uk_credit_operation_no UNIQUE (operation_no),
    CONSTRAINT uk_credit_operation_biz UNIQUE (biz_type, biz_id, operation_type)
);
CREATE INDEX idx_credit_operation_account ON credit_operation (account_id);


-- ============================================================================
-- 四、贷款与还款计划
-- ============================================================================

-- 借款申请表
CREATE TABLE loan_application (
    id                      VARCHAR(64) PRIMARY KEY,  -- 主键，UUID
    loan_id                 VARCHAR(64) NOT NULL,              -- 关联贷款 ID
    customer_id             VARCHAR(64) NOT NULL,              -- 客户 ID
    requested_amount_minor  BIGINT      NOT NULL,              -- 申请金额（最小货币单位）
    term_months             INT         NOT NULL,              -- 期限（月）
    purpose                 VARCHAR(255),                      -- 借款用途
    status                  VARCHAR(16) NOT NULL,              -- SUBMITTED
    created_at              TIMESTAMP   NOT NULL               -- 创建时间（UTC）
);
CREATE INDEX idx_loan_application_customer ON loan_application (customer_id);

-- 贷款表
CREATE TABLE loan (
    id                          VARCHAR(64) PRIMARY KEY, -- 主键，UUID
    loan_no                     VARCHAR(32) NOT NULL,             -- 贷款编号，格式 LN-yyyyMMddHHmmss-xxxxxx
    customer_id                 VARCHAR(64) NOT NULL,             -- 客户 ID
    credit_account_id           VARCHAR(64) NOT NULL,             -- 授信账户 ID
    principal_minor             BIGINT      NOT NULL,             -- 贷款本金（最小货币单位）
    annual_rate                 DECIMAL(9, 6) NOT NULL,           -- 年利率，如 0.240000
    term_months                 INT         NOT NULL,             -- 期限（月）
    currency                    VARCHAR(8)  NOT NULL,             -- 币种
    repayment_method            VARCHAR(24) NOT NULL,             -- EQUAL_PRINCIPAL / EQUAL_INSTALLMENT
    outstanding_principal_minor BIGINT      NOT NULL,             -- 剩余未还本金
    accrued_interest_minor      BIGINT      NOT NULL,             -- 已计提未收利息
    status                      VARCHAR(24) NOT NULL,             -- 状态机，见下方说明
    overdue_days                INT         NOT NULL,             -- 最大逾期天数
    version                     BIGINT      NOT NULL,             -- JPA 乐观锁版本
    created_at                  TIMESTAMP   NOT NULL,             -- 创建时间（UTC）
    updated_at                  TIMESTAMP   NOT NULL,             -- 更新时间（UTC）
    CONSTRAINT uk_loan_no UNIQUE (loan_no)
);
CREATE INDEX idx_loan_customer ON loan (customer_id);
-- loan.status 取值：
--   CREATED / PENDING_APPROVAL / APPROVED / CONTRACT_SIGNED /
--   DISBURSEMENT_PENDING / ACTIVE / OVERDUE / REPAID /
--   DISBURSEMENT_FAILED / REJECTED / CANCELLED

-- 还款计划表：本金、利息、费用分列，已还金额分列记录
CREATE TABLE repayment_schedule (
    id                    VARCHAR(64) PRIMARY KEY,    -- 主键，UUID
    loan_id               VARCHAR(64) NOT NULL,                -- 贷款 ID
    installment_no        INT         NOT NULL,                -- 期次，从 1 开始
    due_date              DATE        NOT NULL,                -- 应还日期（Asia/Manila 业务日期）
    principal_due_minor   BIGINT      NOT NULL,                -- 应还本金
    interest_due_minor    BIGINT      NOT NULL,                -- 应还利息
    fee_due_minor         BIGINT      NOT NULL,                -- 应还费用
    principal_paid_minor  BIGINT      NOT NULL,                -- 已还本金
    interest_paid_minor   BIGINT      NOT NULL,                -- 已还利息
    fee_paid_minor        BIGINT      NOT NULL,                -- 已还费用
    status                VARCHAR(16) NOT NULL                 -- PENDING / PARTIAL / PAID
);
CREATE INDEX idx_schedule_loan ON repayment_schedule (loan_id);


-- ============================================================================
-- 五、合同
-- ============================================================================

-- 借款合同表
CREATE TABLE contract (
    id                VARCHAR(64) PRIMARY KEY,        -- 主键，UUID
    contract_no       VARCHAR(32) NOT NULL,                    -- 合同编号，格式 CT-yyyyMMddHHmmss-xxxxxx
    loan_id           VARCHAR(64) NOT NULL,                    -- 贷款 ID
    customer_id       VARCHAR(64) NOT NULL,                    -- 客户 ID
    contract_version  INT         NOT NULL,                    -- 合同版本号
    status            VARCHAR(16) NOT NULL,                    -- DRAFT / SIGNED / VOID
    content_hash      VARCHAR(64) NOT NULL,                    -- 合同内容 SHA-256 摘要
    signed_at         TIMESTAMP,                               -- 签署时间（UTC）
    created_at        TIMESTAMP   NOT NULL,                    -- 创建时间（UTC）
    CONSTRAINT uk_contract_no UNIQUE (contract_no)
);
CREATE INDEX idx_contract_loan ON contract (loan_id);


-- ============================================================================
-- 六、支付与渠道
-- ============================================================================

-- 支付单表：放款与还款共用；biz_type + biz_id 唯一
CREATE TABLE payment_order (
    id                VARCHAR(64) PRIMARY KEY,        -- 主键，UUID
    payment_no        VARCHAR(32) NOT NULL,                    -- 支付单号，格式 PAY-yyyyMMddHHmmss-xxxxxx
    biz_type          VARCHAR(16) NOT NULL,                    -- DISBURSEMENT / REPAYMENT
    biz_id            VARCHAR(64) NOT NULL,                    -- 业务 ID（放款为 loan_id，还款为 repayment_no）
    loan_id           VARCHAR(64),                             -- 关联贷款 ID
    customer_id       VARCHAR(64) NOT NULL,                    -- 客户 ID
    amount_minor      BIGINT      NOT NULL,                    -- 支付金额（最小货币单位）
    currency          VARCHAR(8)  NOT NULL,                    -- 币种
    payment_channel   VARCHAR(32) NOT NULL,                    -- 支付渠道，当前为 SIMULATED
    status            VARCHAR(16) NOT NULL,                    -- CREATED / REQUESTED / SUCCESS / FAILED / UNKNOWN
    channel_trade_no  VARCHAR(64),                             -- 渠道交易号
    failure_reason    VARCHAR(255),                            -- 失败原因
    created_at        TIMESTAMP   NOT NULL,                    -- 创建时间（UTC）
    updated_at        TIMESTAMP   NOT NULL,                    -- 更新时间（UTC）
    version           BIGINT      NOT NULL,                    -- JPA 乐观锁版本
    CONSTRAINT uk_payment_no UNIQUE (payment_no),
    CONSTRAINT uk_payment_biz UNIQUE (biz_type, biz_id)
);
CREATE INDEX idx_payment_customer ON payment_order (customer_id);

-- 渠道结算流水表：模拟渠道对账文件，等价于生产环境 SFTP 下载的渠道流水
CREATE TABLE channel_statement (
    id                VARCHAR(64) PRIMARY KEY,        -- 主键，UUID
    channel_trade_no  VARCHAR(64) NOT NULL,                    -- 渠道交易号
    payment_no        VARCHAR(32) NOT NULL,                    -- 商户支付单号
    amount_minor      BIGINT      NOT NULL,                    -- 渠道结算金额（最小货币单位）
    currency          VARCHAR(8)  NOT NULL,                    -- 币种
    status            VARCHAR(16) NOT NULL,                    -- SUCCESS / FAILED / UNKNOWN
    settled_at        TIMESTAMP   NOT NULL,                    -- 渠道结算时间（UTC）
    business_date     DATE        NOT NULL,                    -- 渠道业务日期（Asia/Manila）
    created_at        TIMESTAMP   NOT NULL,                    -- 创建时间（UTC）
    CONSTRAINT uk_statement_trade_no UNIQUE (channel_trade_no)
);
CREATE INDEX idx_statement_payment ON channel_statement (payment_no);


-- ============================================================================
-- 七、计息与还款分配
-- ============================================================================

-- 利息计提表：同一贷款同一业务日期唯一
CREATE TABLE interest_accrual (
    id                    VARCHAR(64) PRIMARY KEY,    -- 主键，UUID
    loan_id               VARCHAR(64) NOT NULL,                -- 贷款 ID
    accrual_date          DATE        NOT NULL,                -- 计提业务日期（Asia/Manila）
    principal_base_minor  BIGINT      NOT NULL,                -- 计息本金基数
    annual_rate           DECIMAL(9, 6) NOT NULL,               -- 年利率
    interest_minor        BIGINT      NOT NULL,                -- 当日计提利息
    status                VARCHAR(16) NOT NULL,                -- ACCRUED / POSTED
    created_at            TIMESTAMP   NOT NULL,                -- 创建时间（UTC）
    CONSTRAINT uk_accrual_loan_date UNIQUE (loan_id, accrual_date)
);
CREATE INDEX idx_accrual_loan ON interest_accrual (loan_id);

-- 还款业务单表：一笔支付只生成一次还款分配
CREATE TABLE repayment (
    id                VARCHAR(64) PRIMARY KEY,        -- 主键，UUID
    repayment_no      VARCHAR(32) NOT NULL,                    -- 还款编号，格式 RP-yyyyMMddHHmmss-xxxxxx
    loan_id           VARCHAR(64) NOT NULL,                    -- 贷款 ID
    customer_id       VARCHAR(64) NOT NULL,                    -- 客户 ID
    payment_order_id  VARCHAR(64) NOT NULL,                    -- 支付单 ID
    amount_minor      BIGINT      NOT NULL,                    -- 还款总额
    principal_minor   BIGINT      NOT NULL,                    -- 分配至本金
    interest_minor    BIGINT      NOT NULL,                    -- 分配至利息
    fee_minor         BIGINT      NOT NULL,                    -- 分配至费用
    currency          VARCHAR(8)  NOT NULL,                    -- 币种
    status            VARCHAR(16) NOT NULL,                    -- ALLOCATED / REVERSED
    created_at        TIMESTAMP   NOT NULL,                    -- 创建时间（UTC）
    CONSTRAINT uk_repayment_no UNIQUE (repayment_no),
    CONSTRAINT uk_repayment_payment UNIQUE (payment_order_id)
);
CREATE INDEX idx_repayment_loan ON repayment (loan_id);

-- 还款分配明细表：按费用、利息、本金拆分
CREATE TABLE repayment_allocation (
    id            VARCHAR(64) PRIMARY KEY,            -- 主键，UUID
    repayment_id  VARCHAR(64) NOT NULL,                        -- 还款单 ID
    component     VARCHAR(16) NOT NULL,                        -- FEE / INTEREST / PRINCIPAL
    amount_minor  BIGINT      NOT NULL,                        -- 分配金额
    created_at    TIMESTAMP   NOT NULL                         -- 创建时间（UTC）
);
CREATE INDEX idx_allocation_repayment ON repayment_allocation (repayment_id);


-- ============================================================================
-- 八、账本（复式记账）
-- ============================================================================

-- 账本账户表：会计科目 + 业务维度明细账户
CREATE TABLE ledger_account (
    id            VARCHAR(64) PRIMARY KEY,            -- 主键，UUID
    account_code  VARCHAR(48) NOT NULL,                        -- 会计科目编码，如 LOAN_PRINCIPAL_RECEIVABLE
    account_name  VARCHAR(64) NOT NULL,                        -- 科目名称
    account_type  VARCHAR(16) NOT NULL,                        -- ASSET / LIABILITY / EQUITY / REVENUE / EXPENSE
    normal_side   VARCHAR(8)  NOT NULL,                        -- 正常余额方向：DEBIT / CREDIT
    currency      VARCHAR(8)  NOT NULL,                        -- 币种
    owner_type    VARCHAR(16) NOT NULL,                        -- PLATFORM / CUSTOMER / LOAN / CHANNEL
    owner_id      VARCHAR(64) NOT NULL,                        -- 所有者 ID（平台为 PLATFORM，贷款为 loan_id）
    loan_id       VARCHAR(64),                                 -- 关联贷款 ID（明细账户）
    status        VARCHAR(16) NOT NULL,                        -- ACTIVE
    created_at    TIMESTAMP   NOT NULL,                        -- 创建时间（UTC）
    CONSTRAINT uk_ledger_account UNIQUE (account_code, owner_type, owner_id, currency)
);
CREATE INDEX idx_ledger_account_loan ON ledger_account (loan_id);
-- account_code 取值：
--   LOAN_PRINCIPAL_RECEIVABLE / INTEREST_RECEIVABLE / CASH_BANK /
--   PAYMENT_CLEARING / CUSTOMER_FUNDS_PAYABLE / INTEREST_INCOME /
--   FEE_INCOME / SUSPENSE

-- 账户余额投影表：可由 ledger_entry 重建，不是账务事实的唯一来源
CREATE TABLE ledger_account_balance (
    id                  VARCHAR(64) PRIMARY KEY,      -- 主键，UUID
    account_id          VARCHAR(64) NOT NULL,                  -- 账本账户 ID
    currency            VARCHAR(8)  NOT NULL,                  -- 币种
    debit_total_minor   BIGINT      NOT NULL,                  -- 借方累计发生额
    credit_total_minor  BIGINT      NOT NULL,                  -- 贷方累计发生额
    balance_minor       BIGINT      NOT NULL,                  -- 按正常余额方向计算后的余额
    version             BIGINT      NOT NULL,                  -- 版本号，每次更新 +1
    updated_at          TIMESTAMP   NOT NULL,                  -- 更新时间（UTC）
    CONSTRAINT uk_balance_account UNIQUE (account_id)
);

-- 总账控制余额表：按会计科目汇总，用于总分账对账
CREATE TABLE gl_control_balance (
    id                  VARCHAR(64) PRIMARY KEY,      -- 主键，UUID
    account_code        VARCHAR(48) NOT NULL,                  -- 会计科目编码
    account_type        VARCHAR(16) NOT NULL,                  -- 科目类型
    normal_side         VARCHAR(8)  NOT NULL,                  -- 正常余额方向
    currency            VARCHAR(8)  NOT NULL,                  -- 币种
    debit_total_minor   BIGINT      NOT NULL,                  -- 借方累计发生额
    credit_total_minor  BIGINT      NOT NULL,                  -- 贷方累计发生额
    balance_minor       BIGINT      NOT NULL,                  -- 科目余额
    version             BIGINT      NOT NULL,                  -- 版本号
    updated_at          TIMESTAMP   NOT NULL,                  -- 更新时间（UTC）
    CONSTRAINT uk_gl_control UNIQUE (account_code, currency)
);

-- 账务交易头表：一笔业务事件对应一个交易头，幂等键唯一
CREATE TABLE ledger_transaction (
    id                            VARCHAR(64) PRIMARY KEY, -- 主键，UUID
    transaction_no                VARCHAR(32) NOT NULL,             -- 账务交易号，格式 LT-yyyyMMddHHmmss-xxxxxx
    business_type                 VARCHAR(32) NOT NULL,             -- LOAN_DISBURSEMENT / LOAN_REPAYMENT / INTEREST_ACCRUAL / *_REVERSAL
    business_id                   VARCHAR(64) NOT NULL,             -- 业务 ID（通常为 payment_no、accrual_id）
    idempotency_key               VARCHAR(160) NOT NULL,            -- 幂等键，如 LOAN_DISBURSEMENT:PAY-xxx
    currency                      VARCHAR(8)  NOT NULL,             -- 币种
    status                        VARCHAR(16) NOT NULL,             -- INIT / POSTED / REVERSED
    effective_at                  TIMESTAMP   NOT NULL,             -- 账务生效时间（UTC）
    reversal_of_transaction_id    VARCHAR(64),                      -- 冲正时指向原交易 ID
    created_at                    TIMESTAMP   NOT NULL,             -- 创建时间（UTC）
    CONSTRAINT uk_ledger_tx_no UNIQUE (transaction_no),
    CONSTRAINT uk_ledger_tx_idempotency UNIQUE (idempotency_key)
);
CREATE INDEX idx_ledger_tx_business ON ledger_transaction (business_type, business_id);

-- 账务分录表：一笔交易至少两条分录，借贷合计必须相等
CREATE TABLE ledger_entry (
    id              VARCHAR(64) PRIMARY KEY,          -- 主键，UUID
    transaction_id  VARCHAR(64) NOT NULL,                      -- 账务交易 ID
    account_id      VARCHAR(64) NOT NULL,                      -- 账本账户 ID
    direction       VARCHAR(8)  NOT NULL,                      -- DEBIT（借）/ CREDIT（贷）
    amount_minor    BIGINT      NOT NULL,                      -- 分录金额（最小货币单位）
    currency        VARCHAR(8)  NOT NULL,                      -- 币种
    customer_id     VARCHAR(64),                               -- 客户维度，便于明细查询
    loan_id         VARCHAR(64),                               -- 贷款维度，便于明细查询
    created_at      TIMESTAMP   NOT NULL                       -- 创建时间（UTC）
);
CREATE INDEX idx_entry_tx ON ledger_entry (transaction_id);
CREATE INDEX idx_entry_account ON ledger_entry (account_id);


-- ============================================================================
-- 九、催收
-- ============================================================================

-- 逾期催收案件表：同一贷款唯一
CREATE TABLE collection_case (
    id                    VARCHAR(64) PRIMARY KEY,    -- 主键，UUID
    loan_id               VARCHAR(64) NOT NULL,                -- 贷款 ID
    customer_id           VARCHAR(64) NOT NULL,                -- 客户 ID
    overdue_days          INT         NOT NULL,                -- 最大逾期天数
    overdue_amount_minor  BIGINT      NOT NULL,                -- 逾期未还金额
    status                VARCHAR(16) NOT NULL,                -- OPEN / CLOSED
    created_at            TIMESTAMP   NOT NULL,                -- 创建时间（UTC）
    updated_at            TIMESTAMP   NOT NULL,                -- 更新时间（UTC）
    CONSTRAINT uk_collection_loan UNIQUE (loan_id)
);


-- ============================================================================
-- 十、对账
-- ============================================================================

-- 对账任务表
CREATE TABLE reconciliation_task (
    id                   VARCHAR(64) PRIMARY KEY,     -- 主键，UUID
    task_no              VARCHAR(32) NOT NULL,                 -- 对账任务号，格式 REC-yyyyMMddHHmmss-xxxxxx
    reconciliation_type  VARCHAR(32) NOT NULL,                 -- LOAN_REPAYMENT / PAYMENT_CHANNEL / PAYMENT_LEDGER / GL_SUBLEDGER
    business_date        DATE        NOT NULL,                 -- 业务日期（Asia/Manila）
    currency             VARCHAR(8)  NOT NULL,                 -- 币种
    source_system        VARCHAR(32) NOT NULL,                 -- 源系统：LOAN / PLATFORM_PAYMENT / PAYMENT / GENERAL_LEDGER
    target_system        VARCHAR(32) NOT NULL,                 -- 目标系统：REPAYMENT / PAYMENT_CHANNEL / LEDGER / SUBLEDGER
    status               VARCHAR(24) NOT NULL,                 -- CREATED / COLLECTING / MATCHING / DIFF_DETECTED / RESOLVING / CLOSED / FAILED
    total_count          INT         NOT NULL,                 -- 匹配键总数
    matched_count        INT         NOT NULL,                 -- 匹配成功数
    unmatched_count      INT         NOT NULL,                 -- 未匹配/差异数
    started_at           TIMESTAMP,                            -- 开始时间（UTC）
    finished_at          TIMESTAMP,                            -- 结束时间（UTC）
    CONSTRAINT uk_reconciliation_task_no UNIQUE (task_no)
);

-- 对账原始记录表：标准化后的源/目标快照，保留原始数据便于审计
CREATE TABLE reconciliation_record (
    id                  VARCHAR(64) PRIMARY KEY,      -- 主键，UUID
    task_id             VARCHAR(64) NOT NULL,                  -- 对账任务 ID
    side                VARCHAR(8)  NOT NULL,                  -- SOURCE（源）/ TARGET（目标）
    business_key        VARCHAR(96) NOT NULL,                  -- 匹配键（支付单号/贷款号/科目代码）
    business_id         VARCHAR(64) NOT NULL,                  -- 业务 ID
    amount_minor        BIGINT      NOT NULL,                  -- 标准化金额
    currency            VARCHAR(8)  NOT NULL,                  -- 币种
    transaction_status  VARCHAR(24) NOT NULL,                  -- 标准化状态
    transaction_time    TIMESTAMP   NOT NULL,                  -- 交易时间（UTC）
    source_data         VARCHAR(4000)                          -- 原始报文/关键字段快照
);
CREATE INDEX idx_reconciliation_record_task ON reconciliation_record (task_id);

-- 对账差异表
CREATE TABLE reconciliation_diff (
    id                      VARCHAR(64) PRIMARY KEY,  -- 主键，UUID
    task_id                 VARCHAR(64) NOT NULL,              -- 对账任务 ID
    business_id             VARCHAR(96) NOT NULL,              -- 匹配键
    diff_type               VARCHAR(32) NOT NULL,              -- AMOUNT_MISMATCH / STATUS_MISMATCH / MISSING_IN_TARGET /
                                                               -- MISSING_IN_SOURCE / DUPLICATE / BALANCE_MISMATCH /
                                                               -- PENDING_RECONCILIATION
    source_amount_minor     BIGINT,                            -- 源金额（缺失时为空）
    target_amount_minor     BIGINT,                            -- 目标金额（缺失时为空）
    source_status           VARCHAR(24),                       -- 源状态
    target_status           VARCHAR(24),                       -- 目标状态
    diff_status             VARCHAR(24) NOT NULL,              -- OPEN / AUTO_RESOLVED / MANUAL_REVIEW / RESOLVED / IGNORED
    resolution_type         VARCHAR(32),                       -- AUTO_POST_LEDGER / AUTO_FIX_STATUS / REBUILD_BALANCE /
                                                               -- MANUAL_FIX / REVERSE_LEDGER / IGNORE
    resolution_reference    VARCHAR(96),                       -- 修复引用（如补记的支付单号）
    created_at              TIMESTAMP   NOT NULL,              -- 创建时间（UTC）
    resolved_at             TIMESTAMP                          -- 解决时间（UTC）
);
CREATE INDEX idx_reconciliation_diff_task ON reconciliation_diff (task_id);

-- 差异处理审计表
CREATE TABLE reconciliation_resolution (
    id               VARCHAR(64)  PRIMARY KEY,        -- 主键，UUID
    diff_id          VARCHAR(64)  NOT NULL,                    -- 差异记录 ID
    resolution_type  VARCHAR(32)  NOT NULL,                    -- 处理方式
    operated_by      VARCHAR(64)  NOT NULL,                    -- 操作人（SYSTEM 或人工账号）
    before_data      VARCHAR(4000),                            -- 处理前数据快照
    after_data       VARCHAR(4000),                            -- 处理后数据快照
    reason           VARCHAR(500),                             -- 处理原因
    created_at       TIMESTAMP    NOT NULL                     -- 创建时间（UTC）
);
CREATE INDEX idx_resolution_diff ON reconciliation_resolution (diff_id);
