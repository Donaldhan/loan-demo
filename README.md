# 消费信贷系统（模块化单体）

基于 `design/信贷系统整体设计.md` 与 `design/信贷对账.md` 的实现。工程采用 **Java 17 + Spring Boot 3 + JPA + Flyway**，以「模块化单体」落地领域边界；默认使用 H2 文件库，零中间件即可运行，同时提供 MySQL profile。

---

## 1. 快速开始

### 环境

- JDK 17
- Maven 3.8+

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export PATH="$JAVA_HOME/bin:$PATH"

# 编译 + 集成测试
mvn clean test

# 打包并运行（默认 H2 文件库 ./data/loandb）
mvn clean package
java -jar app/target/app-1.0.0-SNAPSHOT.jar
```

应用启动后监听 `http://localhost:8080`。

### MySQL profile

先创建库 `loan_demo`，再启动：

```bash
java -jar app/target/app-1.0.0-SNAPSHOT.jar --spring.profiles.active=mysql
```

连接参数见 `app/src/main/resources/application-mysql.yml`。

### 模拟支付渠道

`SimulatedPaymentChannelGateway` 用金额末两位稳定复现场景：

| 金额末两位 | 渠道行为 | 平台结果 |
|---|---|---|
| `99` | 渠道失败 | `FAILED` |
| `77` | 渠道实际成功，但响应超时 | `UNKNOWN` |
| 其他 | 成功 | `SUCCESS` |

渠道结算流水写入 `channel_statement`，等价于生产环境从渠道下载的对账文件。

---

## 2. 业务领域划分

工程共有 14 个 Maven 模块。业务模块只依赖 `common-kernel`（以及必要时的上游领域），`app` 负责用例编排与适配。

| 模块 | 限界上下文 | 核心职责 | 关键表 |
|---|---|---|---|
| `common-kernel` | 共享内核 | `Money`（最小货币单位）、币种、业务时钟、业务编号、领域异常 | — |
| `platform` | 基础设施 | Outbox、消费幂等、审计日志 | `outbox_event`、`processed_message`、`audit_log` |
| `identity` | 用户与 KYC | 客户注册、实名认证 | `customer`、`kyc_record` |
| `risk` | 风控 | 信用评分、准入决策 | `risk_assessment` |
| `credit` | 授信 | 额度账户、冻结/释放/转已用、额度流水 | `credit_account`、`credit_operation` |
| `loan` | 贷款 | 借款申请、状态机、还款计划、剩余本金 | `loan`、`loan_application`、`repayment_schedule` |
| `contract` | 合同 | 合同生成、签署、内容摘要 | `contract` |
| `payment` | 支付 | 放款/还款支付单、渠道交互、UNKNOWN 处理、模拟渠道 | `payment_order`、`channel_statement` |
| `interest` | 计息 | 按日计提利息 | `interest_accrual` |
| `repayment` | 还款 | 还款分配（期次内：费用 → 利息 → 本金） | `repayment`、`repayment_allocation` |
| `ledger` | 账本 | 复式记账、余额投影、总账控制账户、冲正 | `ledger_account`、`ledger_transaction`、`ledger_entry`、`ledger_account_balance`、`gl_control_balance` |
| `collection` | 催收 | 逾期案件维护 | `collection_case` |
| `reconciliation` | 对账 | 数据采集端口、标准化、匹配、差异、自动修复、审计 | `reconciliation_task`、`_record`、`_diff`、`_resolution` |
| `app` | 编排与接口 | 放款 Saga、还款用例、REST、对账适配器、Flyway、配置 | — |

### 依赖方向

```mermaid
flowchart LR
    common[common-kernel]
    platform[platform] --> common
    identity[identity] --> common
    risk[risk] --> common
    credit[credit] --> common
    loan[loan] --> common
    contract[contract] --> common
    payment[payment] --> common
    interest[interest] --> common
    ledger[ledger] --> common
    collection[collection] --> common
    reconciliation[reconciliation] --> common
    repayment[repayment] --> loan

    app[app] --> platform
    app --> identity
    app --> risk
    app --> credit
    app --> loan
    app --> contract
    app --> payment
    app --> interest
    app --> repayment
    app --> ledger
    app --> collection
    app --> reconciliation
```

约束：

- `ledger` 不依赖任何业务写模型，只接受会计分录命令。
- `reconciliation` 只定义 `ReconciliationSnapshotPort` / `ReconciliationRepairPort`，由 `app` 提供适配器，避免反向依赖。
- 业务模块之间不共享实体，跨域协作通过服务接口或事件完成。

---

## 3. 核心数据模型

> 带字段注释的完整参考模型见 [schema-model.sql](app/src/main/resources/db/schema-model.sql)；实际建表迁移脚本仍为 [V1__init.sql](app/src/main/resources/db/migration/V1__init.sql)。

### 3.1 金额与币种

- 所有金额字段以 **最小货币单位** 的 `BIGINT` 存储，PHP 为 centavos（1 PHP = 100）。
- API 入参/出参使用 `BigDecimal` 主单位，由 `Money` 统一转换，禁止浮点。
- 业务时区统一 `Asia/Manila`，数据库时间存 UTC，同时保留 `business_date`（对账渠道流水）。

### 3.2 授信模型

```text
credit_account
  id, customer_id, credit_limit_minor, available_minor,
  frozen_minor, used_minor, currency, status, version

available = credit_limit - frozen - used
```

- 额度变更必须走原子条件更新，例如冻结：

```sql
UPDATE credit_account
SET frozen_minor = frozen_minor + ?, available_minor = available_minor - ?, version = version + 1
WHERE id = ? AND available_minor >= ?
```

- `credit_operation` 以 `(biz_type, biz_id, operation_type)` 唯一，保证 Saga 补偿和重复事件不会重复冻结/释放/占用。

### 3.3 贷款与还款计划

```text
loan
  id, loan_no, customer_id, credit_account_id, principal_minor,
  annual_rate, term_months, currency, repayment_method,
  outstanding_principal_minor, accrued_interest_minor,
  status, overdue_days, version

repayment_schedule
  id, loan_id, installment_no, due_date,
  principal_due_minor, interest_due_minor, fee_due_minor,
  principal_paid_minor, interest_paid_minor, fee_paid_minor, status
```

贷款状态机允许分支，而不是单线流程：

```text
CREATED → APPROVED → CONTRACT_SIGNED → DISBURSEMENT_PENDING → ACTIVE
                                                     ↘ DISBURSEMENT_FAILED
CREATED/APPROVED/... → CANCELLED / REJECTED
ACTIVE → OVERDUE → REPAID
```

还款计划采用 **等额本金**：每期本金相同、利息按剩余本金计算，末期本金取余数，金额按最小货币单位四舍五入。

### 3.4 账本模型

| 表 | 作用 |
|---|---|
| `ledger_account` | 会计科目 + 业务维度明细账户（平台/贷款/客户/渠道） |
| `ledger_transaction` | 账务交易头，`idempotency_key` 唯一，支持 `reversal_of_transaction_id` |
| `ledger_entry` | 借贷分录，`DEBIT` / `CREDIT`，不可修改 |
| `ledger_account_balance` | 账户余额投影（可由分录重建） |
| `gl_control_balance` | 按会计科目汇总的总账控制余额，用于总分账对账 |

主要科目：

| 科目 | 类型 | 正常方向 | 说明 |
|---|---|---|---|
| `LOAN_PRINCIPAL_RECEIVABLE` | 资产 | 借方 | 应收本金，按 `loan_id` 建明细账户 |
| `INTEREST_RECEIVABLE` | 资产 | 借方 | 已计提未收利息，按 `loan_id` 建明细账户 |
| `CASH_BANK` | 资产 | 借方 | 平台银行资金 |
| `PAYMENT_CLEARING` | 资产 | 借方 | 渠道清算中资金 |
| `CUSTOMER_FUNDS_PAYABLE` | 负债 | 贷方 | 应付客户资金 |
| `INTEREST_INCOME` | 收入 | 贷方 | 利息收入 |
| `FEE_INCOME` | 收入 | 贷方 | 手续费收入 |
| `SUSPENSE` | 负债 | 贷方 | 暂记科目 |

### 3.5 对账模型

```text
reconciliation_task
  id, task_no, reconciliation_type, business_date, currency,
  source_system, target_system, status,
  total_count, matched_count, unmatched_count, started_at, finished_at

reconciliation_record   -- 标准化后的源/目标快照
reconciliation_diff     -- 差异（类型、金额、状态、处理状态）
reconciliation_resolution -- 差异处理审计（操作人、前后数据、原因）
```

---

## 4. 关键实现

### 4.1 放款 Saga

```mermaid
sequenceDiagram
    participant U as Client
    participant A as LoanDisbursementUseCase
    participant C as Credit
    participant L as Loan
    participant CT as Contract
    participant P as Payment
    participant G as Ledger
    participant O as Outbox

    U->>A: 申请借款
    A->>A: KYC + 风控校验
    A->>L: 创建贷款并审批
    A->>C: 冻结额度（幂等）
    A->>CT: 生成并签署合同
    A->>L: 状态推进至待放款
    A->>P: 创建放款支付单
    alt 渠道成功
        A->>G: 借：应收本金 / 贷：银行存款
        A->>C: 冻结额度转已使用
        A->>L: 激活贷款并生成还款计划
        A->>O: LOAN_DISBURSED
    else 渠道失败
        A->>C: 释放冻结额度
        A->>L: DISBURSEMENT_FAILED
    else 渠道超时
        Note over A,P: 保持 UNKNOWN，不盲目重试
    end
```

补偿原则：合同/状态推进阶段失败时，释放额度并取消贷款；支付超时只进入 `UNKNOWN`，通过渠道查询或对账确认。

放款分录（10,000.00 PHP）：

| 科目 | 借方 | 贷方 |
|---|---:|---:|
| Loan Principal Receivable | 1,000,000 | — |
| Cash / Bank | — | 1,000,000 |

> 若渠道只是受理、尚未结算，应使用 `Payment Clearing` 而不是直接减少银行存款；当前实现假设模拟渠道即时成功。

### 4.2 还款流程

1. `PaymentService` 创建还款支付单（`biz_id = repaymentNo`）。
2. 渠道成功后，`PaymentCompletionService` 统一完成：
   - `RepaymentService` 按期次顺序分配：**费用 → 利息 → 本金**；
   - `LoanService` 更新还款计划与剩余本金；
   - `AccountingService` 生成复式分录；
   - `CreditService` 按已还本金释放已使用额度；
   - `Outbox` 记录 `LOAN_REPAYMENT_RECEIVED`。
3. 还款记录以 `payment_order_id` 唯一，重复消息不会重复分配。

还款分录示例（本金 1,000.00 + 利息 100.00）：

| 科目 | 借方 | 贷方 |
|---|---:|---:|
| Cash / Bank | 110,000 | — |
| Loan Principal Receivable | — | 100,000 |
| Interest Receivable（已计提部分） | — | 10,000 |
| Interest Income（未计提部分） | — | 按差额 |
| Fee Income | — | 费用部分 |

利息优先冲减已计提的 `Interest Receivable`，不足部分确认 `Interest Income`，避免重复确认收入。

### 4.3 Ledger Posting

`LedgerService.post` 在**同一个本地事务**内完成：

1. 按 `idempotency_key` 查重，命中直接返回；
2. 校验至少两条分录、金额为正、按币种 `ΣDebit = ΣCredit`；
3. 写入交易头（`INIT`）与分录；
4. 按 `account_id` 固定顺序加锁更新余额投影；
5. 同步更新总账控制余额；
6. 交易头置为 `POSTED` 后提交。

其他规则：

- 已入账分录不可修改；错误通过 `reverse` 生成方向相反的冲正交易。
- 余额表只是投影，`rebuildBalances()` 可从 `ledger_entry` 全量重建。
- 并发更新使用悲观行锁；多账户交易按 `account_id` 排序降低死锁风险。

利息计提分录：

| 科目 | 借方 | 贷方 |
|---|---:|---:|
| Interest Receivable | 日利息 | — |
| Interest Income | — | 日利息 |

### 4.4 Outbox 与幂等消费

- 业务写操作与 `outbox_event` 在同一本地事务提交。
- `OutboxPoller` 定时扫描 `NEW` 事件，`OutboxDispatcher` 按 `event_type` 分发。
- 消费幂等由 `processed_message(event_id + consumer)` 主键兜底。
- 当前 `AuditLogHandler` 消费全部事件写入 `audit_log`；生产可替换为 Kafka 生产者/消费者。

### 4.5 支付超时

`PaymentService.request` 捕获 `ChannelTimeoutException` 后将支付单置为 `UNKNOWN`，不认定失败。`refreshFromChannel` 根据商户支付单号查询渠道：

- 渠道确认成功 → `SUCCESS`，并触发幂等补记账与业务完成；
- 渠道确认失败 → `FAILED`，才允许重新发起；
- 渠道仍未知 → 保持 `UNKNOWN`，进入对账差异 `PENDING_RECONCILIATION`。

---

## 5. 对账方案

### 5.1 四类对账

| 类型 | 源 | 目标 | 核对内容 |
|---|---|---|---|
| `LOAN_REPAYMENT` | Loan 已还本金 | Repayment 累计已还本金 | 业务状态与本金一致性 |
| `PAYMENT_CHANNEL` | 平台支付单 | 渠道结算流水 | 资金状态、金额、缺失/重复 |
| `PAYMENT_LEDGER` | 支付成功单 | 账本分录 | 每笔成功支付是否入账 |
| `GL_SUBLEDGER` | 总账控制余额 | 明细账户余额汇总 | `GL = Σ SubLedger` |

### 5.2 执行流程

```mermaid
flowchart LR
    A[数据采集] --> B[标准化]
    B --> C[匹配]
    C --> D[差异检测]
    D --> E{是否存在差异}
    E -- 否 --> F[CLOSED]
    E -- 是 --> G[差异分类]
    G --> H{自动修复支持?}
    H -- 是 --> I[幂等补记/修状态/重建余额]
    H -- 否 --> J[人工审核]
    I --> K[重新采集并复检]
    J --> K
    K --> L{差异是否消除}
    L -- 是 --> F
    L -- 否 --> M[DIFF_DETECTED]
```

- 匹配键优先使用业务唯一号（支付单号 / 贷款号 / 科目代码）。
- 金额比较使用最小货币单位整数。
- 状态比较仅用于 `PAYMENT_CHANNEL` 与 `PAYMENT_LEDGER`，避免贷款业务状态与账务状态语义混用。
- 对账任务状态：`CREATED → COLLECTING → MATCHING → RESOLVING → CLOSED / DIFF_DETECTED / FAILED`。
- 每次差异处理写入 `reconciliation_resolution`，保留操作人、原因、处理前后数据。

### 5.3 差异类型与自动修复边界

| 差异类型 | 含义 | 处理 |
|---|---|---|
| `MISSING_IN_TARGET` | 支付成功但账本无分录 | **自动补记账**（`AUTO_POST_LEDGER`） |
| `STATUS_MISMATCH` | 平台 UNKNOWN、渠道成功 | **自动查渠道并修状态**（`AUTO_FIX_STATUS`） |
| `PENDING_RECONCILIATION` | 目标暂未到达 | 先查渠道；仍未知进入人工 |
| `BALANCE_MISMATCH` | 总账与明细账余额不一致 | **从分录重建余额**（`REBUILD_BALANCE`） |
| `MISSING_IN_SOURCE` | 渠道有流水、平台无支付单 | 人工调查 |
| `DUPLICATE` | 同一业务号多条记录 | 人工审核/冲正 |
| `AMOUNT_MISMATCH` | 金额不一致 | 人工审核 |
| `LOAN_REPAYMENT` 差异 | 本金/状态不一致 | 人工审核 |

自动修复必须满足证据充分且动作幂等：**支付成功但账本缺失只能补记账，不能再次扣款或放款。**

### 5.4 跨期与时间

- 数据库存 UTC，业务日期按 `Asia/Manila` 计算。
- 渠道结算日期、银行入账日期、平台账务生效时间分别建模，不能用 `created_at` 代替全部时间。
- 目标暂未到达时保留 `PENDING_RECONCILIATION`，由重跑或定时任务延迟收敛，而不是立即判定资金丢失。

---

## 6. API 一览

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/customers` | 创建客户 |
| POST | `/api/customers/{id}/kyc` | KYC 认证 |
| GET | `/api/customers/{id}` | 查询客户 |
| POST | `/api/customers/{id}/credit-account` | 开立授信账户 |
| GET | `/api/customers/{id}/credit-account` | 查询授信账户 |
| POST | `/api/loans` | 申请并放款 |
| GET | `/api/loans/{id}` | 查询贷款 |
| GET | `/api/loans/{id}/schedules` | 查询还款计划 |
| POST | `/api/loans/{id}/repayments` | 发起还款 |
| POST | `/api/loans/{id}/interest-accruals` | 按日计提利息 |
| POST | `/api/loans/{id}/refresh-overdue` | 刷新逾期与催收案件 |
| GET | `/api/payments/{paymentNo}` | 查询支付单 |
| POST | `/api/payments/{paymentNo}/refresh` | 查询渠道并推进支付 |
| GET | `/api/ledger/transactions/{transactionId}` | 查询账务交易及分录 |
| GET | `/api/ledger/accounts/{accountId}/balance` | 查询账户余额 |
| GET | `/api/ledger/control-balances` | 总账控制余额 |
| GET | `/api/ledger/subledger-balances` | 明细账余额汇总 |
| POST | `/api/reconciliation/tasks` | 触发指定类型对账 |
| POST | `/api/reconciliation/tasks/run-all` | 触发四类对账 |
| GET | `/api/reconciliation/tasks/{id}` | 查询任务 |
| GET | `/api/reconciliation/tasks/{id}/diffs` | 查询差异 |
| GET | `/api/reconciliation/tasks/{id}/records` | 查询原始记录 |
| POST | `/api/reconciliation/tasks/{id}/rerun` | 重跑并复核 |

### 示例调用

```bash
# 1. 客户 + KYC
CUSTOMER=$(curl -s -X POST localhost:8080/api/customers \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Juan Dela Cruz","mobile":"09171234567"}' | jq -r .id)

curl -s -X POST localhost:8080/api/customers/$CUSTOMER/kyc \
  -H 'Content-Type: application/json' \
  -d '{"idType":"PASSPORT","idNumber":"P1234567"}'

# 2. 授信 20,000 PHP
curl -s -X POST localhost:8080/api/customers/$CUSTOMER/credit-account \
  -H 'Content-Type: application/json' \
  -d '{"limit":20000.00,"currency":"PHP"}'

# 3. 借款 10,000 PHP / 12 期
curl -s -X POST localhost:8080/api/loans \
  -H 'Content-Type: application/json' \
  -d "{\"customerId\":\"$CUSTOMER\",\"amount\":10000.00,\"termMonths\":12,\"purpose\":\"working capital\"}"

# 4. 计提一天利息并偿还首期
curl -s -X POST localhost:8080/api/loans/{loanId}/interest-accruals
curl -s -X POST localhost:8080/api/loans/{loanId}/repayments \
  -H 'Content-Type: application/json' -d '{"amount":1033.33}'

# 5. 触发四类对账
curl -s -X POST 'localhost:8080/api/reconciliation/tasks/run-all?businessDate=2026-12-08'
```

---

## 7. 测试覆盖

`app/src/test/java/com/loandemo/app/CreditPlatformIntegrationTest.java` 覆盖：

| 场景 | 断言 |
|---|---|
| 放款全链路 | 贷款 `ACTIVE`、12 期计划、额度冻结转已用、借贷平衡 |
| 重复记账 | 同一支付单只有一笔账务交易 |
| 还款分配 | 本金/利息拆分正确、剩余本金与额度同步减少、分录平衡 |
| 支付超时 | 支付单 `UNKNOWN`，对账后自动确认成功并激活贷款 |
| 支付成功但缺账务 | 对账自动补记账，不重复扣款，贷款最终激活 |
| 总分账不一致 | 自动从分录重建余额并关闭差异 |

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
mvn test
```

---

## 8. 设计取舍

- **模块化单体而非多进程微服务**：保留清晰限界上下文和 Outbox 接口，降低演示与本地运行成本；拆分微服务时领域边界和事件契约可直接复用。
- **默认 H2、可选 MySQL**：Flyway 脚本保持通用 SQL；生产建议 MySQL 8 + 独立对账库/只读副本。
- **账本余额可重建**：余额表和总账控制余额都是投影，任何不一致都优先从分录重建，禁止直接改余额。
- **自动修复有边界**：只处理证据充分、动作幂等的差异；涉及资金真实性或状态冲突的差异一律人工审核。
- **对账快照当前为全量**：生产应按业务日/时间窗口采集，并支持渠道文件（SFTP）与分批分页；匹配键和差异模型无需变化。
