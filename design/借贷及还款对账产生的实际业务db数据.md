下面以之前的 Juan 消费信贷案例为基础，构造一套完整的数据库数据快照，把以下数据关联起来：

1. 用户及账户数据。
2. 信贷额度和额度冻结、使用情况。
3. 借款申请及放款支付单。
4. 贷款及还款计划。
5. 利息计提记录。
6. 还款支付单及还款分配。
7. 会计账本交易、借贷分录、账户余额。
8. 对账记录及对账结果。

我们沿用之前的业务参数：

- 借款本金：10,000 PHP。
- 总授信额度：20,000 PHP。
- 12 期等额本金。
- 第一期间本金：1,000 PHP。
- 第一期利息：100 PHP。
- 手续费：20 PHP。
- 第一次还款：1,120 PHP。
- 还款前已经计提利息：60 PHP。

**说明：下面给出的是基于此前讨论的业务模型构造的关联 SQL 数据示例，不是从 GitHub 实时导出的真实数据库记录。** 表字段会采用清晰的示例命名；实际仓库字段和枚举值需要以对应实体及 Migration 为准。

# **一、整体数据库关系**

## **消费信贷数据库 ER 关系**

**customer**

用户主档

**credit_account**

授信额度账户

**loan_application → loan**

借款申请及贷款合同

**repayment_schedule**

每期应还计划

**payment_order**

支付订单

**interest_accrual**

利息计提

**repayment**

还款分配结果

**ledger_transaction**

账务交易主表

**ledger_entry**

借贷分录

**ledger_account_balance**

账户余额

**reconciliation**

业务、支付、账本、总账对账

这里将业务主表和账本表分开，是为了保证业务状态与会计事实可以分别追溯。

# **二、统一业务主键和测试数据**

为了方便追踪，统一使用以下 ID。

| 对象     | ID     | 业务编号        |
| ------ | ------ | ----------- |
| 客户     | C001   | CUST001     |
| KYC    | KYC001 | —           |
| 授信账户   | CA001  | —           |
| 借款申请   | LA001  | —           |
| 贷款     | L001   | LN001       |
| 合同     | CT001  | CONTRACT001 |
| 放款支付单  | PO001  | PAY_DIS001  |
| 还款计划   | RS001  | 第一期         |
| 利息计提   | IA001  | —           |
| 还款支付单  | PO002  | PAY_REP001  |
| 还款记录   | RP001  | REP001      |
| 放款账务交易 | LT001  | —           |
| 计息账务交易 | LT002  | —           |
| 还款账务交易 | LT003  | —           |

金额统一使用最小货币单位：

\\[ 1 PHP=100\ centavos \\]

例如：

| PHP       | 数据库存储值    |
| --------- | --------- |
| 10,000.00 | 1,000,000 |
| 1,000.00  | 100,000   |
| 100.00    | 10,000    |
| 20.00     | 2,000     |
| 1,120.00  | 112,000   |

**需要先修正前面案例中的一个计算问题：** 10,000 PHP 分 12 期等额本金，每期本金不是 1,000 PHP，而是约 833.33 PHP。为了保持 12 期等额本金与仓库模型一致，下面采用：

- 第一期本金：833.33 PHP。
- 第一期利息：100 PHP。
- 第一期手续费：20 PHP。
- 第一期还款：953.33 PHP。

其中 60 PHP 利息已经计提，40 PHP 尚未计提。

# **三、用户账户数据**

仓库真实的用户表是 `customer`，KYC 表是 `kyc_record`。

对应字段可以在 schema-model.sql 中找到。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub



### **3.1 customer**

| id   | customer_no | full_name      | mobile      | status |
| ---- | ----------- | -------------- | ----------- | ------ |
| C001 | CUST001     | Juan Dela Cruz | 09171234567 | ACTIVE |

示例 SQL：

```
INSERT INTO customer (
    id, customer_no, full_name,
    mobile, status, created_at
) VALUES (
    'C001', 'CUST001',
    'Juan Dela Cruz', '09171234567',
    'ACTIVE', '2026-11-01 02:00:00'
);
```

### **3.2 kyc_record**

| id     | customer_id | id_type | id_number_masked | status   |
| ------ | ----------- | ------- | ---------------- | -------- |
| KYC001 | C001        | ID_CARD | \*\*\*\*1234     | VERIFIED |

这里不保存完整证件号，只保存脱敏信息。

# **四、信贷额度数据**

仓库使用两个核心表：

- `credit_account`：授信账户当前状态。
- `credit_operation`：每次额度变更流水。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub

## **4.1 credit_account**

放款完成并且第一次还款完成之后，最终数据如下：

| 字段                 | 值         | PHP       |
| ------------------ | --------- | --------- |
| id                 | CA001     | —         |
| customer_id        | C001      | —         |
| credit_limit_minor | 2,000,000 | 20,000    |
| available_minor    | 1,083,333 | 10,833.33 |
| frozen_minor       | 0         | 0         |
| used_minor         | 916,667   | 9,166.67  |
| currency           | PHP       | —         |
| status             | ACTIVE    | —         |
| version            | 3         | —         |

关键公式：

\\[ Available=Limit-Frozen-Used \\]

\\[ 1,083,333=2,000,000-0-916,667 \\]

## **4.2 credit_operation**

这张表非常重要，它记录额度变化的历史。

| id    | operation_type | amount_minor | biz_type  | biz_id |
| ----- | -------------- | ------------ | --------- | ------ |
| CO001 | FREEZE         | 1,000,000    | LOAN      | L001   |
| CO002 | CONSUME        | 1,000,000    | LOAN      | L001   |
| CO003 | REPAY_RELEASE  | 83,333       | REPAYMENT | RP001  |

对应业务过程：

**授信额度变化时间线**

1. **初始授信**

   可用 20,000 PHP，冻结 0，已用 0
2. **申请借款，冻结 10,000 PHP**

   可用 10,000，冻结 10,000，已用 0
3. **放款成功，冻结转已用**

   可用 10,000，冻结 0，已用 10,000
4. **第一次还款，释放本金 833.33 PHP**

   可用 10,833.33，冻结 0，已用 9,166.67

这里有一个容易忽略的点：

`credit_operation` 是额度操作流水，不是会计账本流水。

例如 `REPAY_RELEASE` 只恢复授信额度，不应该因此再产生一笔银行资金分录。

# **五、借款及放款数据**

真实表结构为：

- `loan_application`
- `loan`
- `contract`
- `payment_order`

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub+2

## **5.1 loan_application**

| 字段                     | 值         |
| ---------------------- | --------- |
| id                     | LA001     |
| loan_id                | L001      |
| customer_id            | C001      |
| requested_amount_minor | 1,000,000 |
| term_months            | 12        |
| purpose                | CONSUMER  |
| status                 | SUBMITTED |

申请金额为 10,000 PHP。

## **5.2 loan**

| 字段                          | 放款前                  | 放款后、首次还款后       |
| --------------------------- | -------------------- | --------------- |
| id                          | L001                 | L001            |
| loan_no                     | LN001                | LN001           |
| customer_id                 | C001                 | C001            |
| credit_account_id           | CA001                | CA001           |
| principal_minor             | 1,000,000            | 1,000,000       |
| annual_rate                 | 0.120000             | 0.120000        |
| term_months                 | 12                   | 12              |
| repayment_method            | EQUAL_PRINCIPAL      | EQUAL_PRINCIPAL |
| outstanding_principal_minor | 1,000,000            | 916,667         |
| accrued_interest_minor      | 0                    | 0               |
| status                      | DISBURSEMENT_PENDING | ACTIVE          |
| overdue_days                | 0                    | 0               |
| version                     | —                    | 随更新递增           |

注意：

`principal_minor` 是合同原始本金，不随着还款减少。

真正减少的是：

```
outstanding_principal_minor
```

这两个字段不能混淆。

## **5.3 contract**

| id    | contract_no | loan_id | customer_id | contract_version | status |
| ----- | ----------- | ------- | ----------- | ---------------- | ------ |
| CT001 | CONTRACT001 | L001    | C001        | 1                | SIGNED |

`content_hash` 保存合同内容的 SHA-256 摘要。

## **5.4 payment_order：放款支付单**

| 字段               | 值            |
| ---------------- | ------------ |
| id               | PO001        |
| payment_no       | PAY_DIS001   |
| biz_type         | DISBURSEMENT |
| biz_id           | L001         |
| loan_id          | L001         |
| customer_id      | C001         |
| amount_minor     | 1,000,000    |
| currency         | PHP          |
| payment_channel  | SIMULATED    |
| status           | SUCCESS      |
| channel_trade_no | CH_DIS001    |

这条记录说明：

平台向渠道发起 10,000 PHP 放款，渠道确认成功。

## **5.5 channel_statement**

| id    | payment_no | channel_trade_no | amount_minor | status  | business_date |
| ----- | ---------- | ---------------- | ------------ | ------- | ------------- |
| CS001 | PAY_DIS001 | CH_DIS001        | 1,000,000    | SUCCESS | 2026-11-01    |

这条数据用于后续 `PAYMENT_CHANNEL` 对账。

# **六、还款计划数据**

真实表为 `repayment_schedule`。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub

假设每月 1 日还款，12 期等额本金。

## **6.1 repayment_schedule**

这里列出全部 12 期，金额单位为 PHP，数据库实际存 centavos。

```
| 期次 | 应还日期       | 应还本金   | 应还利息   | 手续费 | 期次状态    |
| -- | ---------- | ------ | ------ | --- | ------- |
| 1  | 2026-12-01 | 833.33 | 100.00 | 20  | PAID    |
| 2  | 2027-01-01 | 833.33 | 91.67  | 20  | PENDING |
| 3  | 2027-02-01 | 833.33 | 83.33  | 20  | PENDING |
| 4  | 2027-03-01 | 833.33 | 75.00  | 20  | PENDING |
| 5  | 2027-04-01 | 833.33 | 66.67  | 20  | PENDING |
| 6  | 2027-05-01 | 833.33 | 58.33  | 20  | PENDING |
| 7  | 2027-06-01 | 833.33 | 50.00  | 20  | PENDING |
| 8  | 2027-07-01 | 833.33 | 41.67  | 20  | PENDING |
| 9  | 2027-08-01 | 833.33 | 33.33  | 20  | PENDING |
| 10 | 2027-09-01 | 833.33 | 25.00  | 20  | PENDING |
| 11 | 2027-10-01 | 833.33 | 16.67  | 20  | PENDING |
| 12 | 2027-11-01 | 833.37 | 8.33   | 20  | PENDING |

```

最后一期本金做尾差调整，保证总本金严格等于 10,000 PHP。

以第一期为例：

| 字段                   | 存储值        |
| -------------------- | ---------- |
| id                   | RS001      |
| loan_id              | L001       |
| installment_no       | 1          |
| due_date             | 2026-12-01 |
| principal_due_minor  | 83,333     |
| interest_due_minor   | 10,000     |
| fee_due_minor        | 2,000      |
| principal_paid_minor | 83,333     |
| interest_paid_minor  | 10,000     |
| fee_paid_minor       | 2,000      |
| status               | PAID       |

其余 11 期的已还金额均为 0。

注意：这里的还款计划是演示数据，利息按剩余本金计算并四舍五入到分；实际生成时还要以仓库的计划生成算法为准。

# **七、利息计提数据**

真实表为 `interest_accrual`，一笔贷款同一个业务日期只能有一条计提记录。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub



本案例假设第一期应收利息为 100 PHP，其中还款前已经累计计提 60 PHP。

数据库字段示例：

| 字段                   | 值          |
| -------------------- | ---------- |
| id                   | IA001      |
| loan_id              | L001       |
| accrual_date         | 2026-11-30 |
| principal_base_minor | 1,000,000  |
| annual_rate          | 0.120000   |
| interest_minor       | 6,000      |
| status               | POSTED     |

这里的 6,000 是演示用的累计计提金额。**真实数据库应当是每日多条记录，累计查询得到 6,000，而不是把累计金额全部写成某一天的日计提。**

例如查询累计计提：

```
SELECT
    loan_id,
    SUM(interest_minor) AS accrued_interest
FROM interest_accrual
WHERE loan_id = 'L001'
  AND status = 'POSTED'
GROUP BY loan_id;
```

结果：

| loan_id | accrued_interest |
| ------- | ---------------- |
| L001    | 6,000            |

即 60 PHP。

对应账本已经产生：

```
借：INTEREST_RECEIVABLE    6,000
贷：INTEREST_INCOME        6,000
```

# **八、还款支付及还款分配数据**

这里涉及三个真实表：

- `payment_order`
- `repayment`
- `repayment_allocation`

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub

## **8.1 还款支付单 payment_order**

用户第一期应还：

\\[ 833.33+100+20=953.33 \\]

数据库记录：

| 字段               | 值          |
| ---------------- | ---------- |
| id               | PO002      |
| payment_no       | PAY_REP001 |
| biz_type         | REPAYMENT  |
| biz_id           | REP001     |
| loan_id          | L001       |
| customer_id      | C001       |
| amount_minor     | 95,333     |
| currency         | PHP        |
| payment_channel  | SIMULATED  |
| status           | SUCCESS    |
| channel_trade_no | CH_REP001  |

## **8.2 channel_statement**

| id    | payment_no | channel_trade_no | amount_minor | status  |
| ----- | ---------- | ---------------- | ------------ | ------- |
| CS002 | PAY_REP001 | CH_REP001        | 95,333       | SUCCESS |

这样平台支付单和渠道流水都记录了 953.33 PHP。

## **8.3 repayment**

还款金额分配完成后，生成一条还款记录：

| 字段               | 值         |
| ---------------- | --------- |
| id               | RP001     |
| repayment_no     | REP001    |
| loan_id          | L001      |
| customer_id      | C001      |
| payment_order_id | PO002     |
| amount_minor     | 95,333    |
| principal_minor  | 83,333    |
| interest_minor   | 10,000    |
| fee_minor        | 2,000     |
| currency         | PHP       |
| status           | ALLOCATED |

注意：

`repayment.amount_minor` 是实际还款总额。

`principal_minor`、`interest_minor` 和 `fee_minor` 是分配后的组成部分。

校验：

\\[ 95,333=83,333+10,000+2,000 \\]

## **8.4 repayment_allocation**

还款分配明细：

| id     | repayment_id | component | amount_minor | PHP    |
| ------ | ------------ | --------- | ------------ | ------ |
| RPA001 | RP001        | FEE       | 2,000        | 20.00  |
| RPA002 | RP001        | INTEREST  | 10,000       | 100.00 |
| RPA003 | RP001        | PRINCIPAL | 83,333       | 833.33 |

为什么有了 `repayment` 还需要 `repayment_allocation`？

因为：

- `repayment` 记录整笔还款的汇总。
- `repayment_allocation` 记录费用、利息、本金的具体分配。

后续如果要扩展罚息、滞纳金、其他费用，可以进一步扩展分配组件，而不必改变还款主记录的基本结构。

## **8.5 还款后的 loan 数据**

| 字段                          | 还款前       | 还款后       |
| --------------------------- | --------- | --------- |
| principal_minor             | 1,000,000 | 1,000,000 |
| outstanding_principal_minor | 1,000,000 | 916,667   |
| accrued_interest_minor      | 6,000     | 0         |
| status                      | ACTIVE    | ACTIVE    |
| overdue_days                | 0         | 0         |

这里应当区分：

- 原始本金不变。
- 剩余本金减少。
- 已计提未收利息因为已经收回而清零。

# **九、账本账户数据：ledger_account**

现在进入最重要的部分。

仓库并不是直接在 `ledger_entry` 里写科目名称，而是通过 `ledger_account` 关联会计科目和业务维度。

例如，同一个 `LOAN_PRINCIPAL_RECEIVABLE` 科目，可以有多个贷款明细账户。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub

我们创建以下 5 个账本账户：

| id     | account_code              | account_type | normal_side | owner_type | owner_id |
| ------ | ------------------------- | ------------ | ----------- | ---------- | -------- |
| ACC001 | CASH_BANK                 | ASSET        | DEBIT       | PLATFORM   | PLATFORM |
| ACC002 | LOAN_PRINCIPAL_RECEIVABLE | ASSET        | DEBIT       | LOAN       | L001     |
| ACC003 | INTEREST_RECEIVABLE       | ASSET        | DEBIT       | LOAN       | L001     |
| ACC004 | INTEREST_INCOME           | REVENUE      | CREDIT      | PLATFORM   | PLATFORM |
| ACC005 | FEE_INCOME                | REVENUE      | CREDIT      | PLATFORM   | PLATFORM |

这些账户的币种都是 PHP，状态均为 ACTIVE。

这里体现出一个重要的设计：

**CASH_BANK 是平台级账户，而贷款本金和应收利息是贷款级明细账户。**

例如：

```
CASH_BANK
    ├── 平台放款
    ├── 平台还款
    └── 其他资金交易

LOAN_PRINCIPAL_RECEIVABLE
    ├── L001：10,000 PHP
    ├── L002：5,000 PHP
    └── L003：8,000 PHP
```

平台可以通过贷款维度追踪每笔贷款的应收本金。

# **十、账本交易数据：ledger_transaction**

真实表：

```
ledger_transaction
```

一笔业务事件对应一个账务交易头。

本案例有三个交易：

1. 放款交易。
2. 利息计提交易。
3. 还款交易。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub

| id    | transaction_no | business_type     | business_id | idempotency_key              | status |
| ----- | -------------- | ----------------- | ----------- | ---------------------------- | ------ |
| LT001 | TX001          | LOAN_DISBURSEMENT | PAY_DIS001  | LOAN_DISBURSEMENT:PAY_DIS001 | POSTED |
| LT002 | TX002          | INTEREST_ACCRUAL  | IA001       | INTEREST_ACCRUAL:IA001       | POSTED |
| LT003 | TX003          | LOAN_REPAYMENT    | PAY_REP001  | LOAN_REPAYMENT:PAY_REP001    | POSTED |

三个交易的币种都是 PHP。

`effective_at` 分别记录各笔业务的账务生效时间。

这里尤其值得关注：

`idempotency_key` 是防止重复入账的重要约束。

例如还款支付回调重复三次：

```
LOAN_REPAYMENT:PAY_REP001
LOAN_REPAYMENT:PAY_REP001
LOAN_REPAYMENT:PAY_REP001
```

最终只允许产生一笔有效的还款账务交易。

# **十一、账本分录数据：ledger_entry**

这是整套数据库最重要的表之一。

`ledger_entry` 记录每笔账务交易的借贷方向、金额、会计账户和业务维度。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub



## **11.1 放款分录 LT001**

借款人获得 10,000 PHP。

| id   | transaction_id | account_id | direction | amount_minor |
| ---- | -------------- | ---------- | --------- | ------------ |
| E001 | LT001          | ACC002     | DEBIT     | 1,000,000    |
| E002 | LT001          | ACC001     | CREDIT    | 1,000,000    |

对应会计分录：

```
借：LOAN_PRINCIPAL_RECEIVABLE   10,000
贷：CASH_BANK                   10,000
```

## **11.2 利息计提分录 LT002**

累计计提利息 60 PHP。

| id   | transaction_id | account_id | direction | amount_minor |
| ---- | -------------- | ---------- | --------- | ------------ |
| E003 | LT002          | ACC003     | DEBIT     | 6,000        |
| E004 | LT002          | ACC004     | CREDIT    | 6,000        |

对应：

```
借：INTEREST_RECEIVABLE       60
贷：INTEREST_INCOME           60
```

## **11.3 还款分录 LT003**

实际还款 953.33 PHP。

| id   | transaction_id | account_id | direction | amount_minor |
| ---- | -------------- | ---------- | --------- | ------------ |
| E005 | LT003          | ACC001     | DEBIT     | 95,333       |
| E006 | LT003          | ACC002     | CREDIT    | 83,333       |
| E007 | LT003          | ACC003     | CREDIT    | 6,000        |
| E008 | LT003          | ACC004     | CREDIT    | 4,000        |
| E009 | LT003          | ACC005     | CREDIT    | 2,000        |

对应：

```
借：CASH_BANK                  953.33

贷：LOAN_PRINCIPAL_RECEIVABLE  833.33
贷：INTEREST_RECEIVABLE         60.00
贷：INTEREST_INCOME             40.00
贷：FEE_INCOME                  20.00
```

借贷平衡：

\\[ 95,333=83,333+6,000+4,000+2,000 \\]

LT003 借贷平衡

注意这里 `ledger_entry` 中的 `loan_id` 都应该是 L001，`customer_id` 都应该是 C001，这样才能支持按客户、贷款查询账务明细。

# **十二、账本余额数据：ledger_account_balance**

这张表是余额投影，不是原始账务事实。

仓库中有三个关键字段：

- `debit_total_minor`：借方累计发生额。
- `credit_total_minor`：贷方累计发生额。
- `balance_minor`：根据科目正常余额方向计算出的余额。

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub

根据刚才三笔交易，最终余额变化如下：

| 账户                               | 借方累计      | 贷方累计      | 期末余额           |
| -------------------------------- | --------- | --------- | -------------- |
| ACC001 CASH_BANK                 | 95,333    | 1,000,000 | 期初余额 - 904,667 |
| ACC002 LOAN_PRINCIPAL_RECEIVABLE | 1,000,000 | 83,333    | 916,667        |
| ACC003 INTEREST_RECEIVABLE       | 6,000     | 6,000     | 0              |
| ACC004 INTEREST_INCOME           | 0         | 10,000    | 10,000         |
| ACC005 FEE_INCOME                | 0         | 2,000     | 2,000          |

假设平台银行账户在这笔贷款业务开始前已有 100,000 PHP：

\\[ 期末银行余额=100,000-10,000+953.33 \\]

\\[ =90,953.33 \\]

也就是说，`ACC001` 的期末实际余额为 90,953.33 PHP。

而其他账户的余额可以直接从本案例的分录计算。

这里的 10,000 PHP 原始银行存款属于业务开始前的已有余额，实际账本中应有对应的期初账务记录。

# **十三、总账控制余额：gl_control_balance**

除了每个账户的余额，仓库还维护总账科目汇总：

```
gl_control_balance
```

它的作用是把同一会计科目下的所有明细账户汇总起来。

例如：

```
LOAN_PRINCIPAL_RECEIVABLE
    ├── ACC002（L001）= 9,166.67
    ├── ACC006（L002）= 5,000.00
    └── ACC007（L003）= 8,000.00
```

那么：

\\[ GL=9,166.67+5,000+8,000 \\]

\\[ GL=22,166.67 \\]

本案例 L001 的总账控制余额数据：

| account_code              | account_type | normal_side | debit_total_minor | credit_total_minor | balance_minor |
| ------------------------- | ------------ | ----------- | ----------------- | ------------------ | ------------- |
| LOAN_PRINCIPAL_RECEIVABLE | ASSET        | DEBIT       | 1,000,000         | 83,333             | 916,667       |
| INTEREST_RECEIVABLE       | ASSET        | DEBIT       | 6,000             | 6,000              | 0             |
| INTEREST_INCOME           | REVENUE      | CREDIT      | 0                 | 10,000             | 10,000        |
| FEE_INCOME                | REVENUE      | CREDIT      | 0                 | 2,000              | 2,000         |

其中总账表实际是按科目、币种汇总的，所以这里列出的是本案例单笔贷款对总账余额的贡献。

对于 `CASH_BANK`，则需要汇总平台所有资金交易，而不是只统计 L001。

# **十四、对账数据：reconciliation_task**

最后来看对账数据库。

仓库设计了四种对账类型：

- LOAN_REPAYMENT
- PAYMENT_CHANNEL
- PAYMENT_LEDGER
- GL_SUBLEDGER

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub

我们假设本次业务完成后执行四类对账，全部通过。

## **14.1 reconciliation_task**

| id     | task_no | reconciliation_type | source_system    | target_system   | status |
| ------ | ------- | ------------------- | ---------------- | --------------- | ------ |
| REC001 | REC001  | LOAN_REPAYMENT      | LOAN             | REPAYMENT       | CLOSED |
| REC002 | REC002  | PAYMENT_CHANNEL     | PLATFORM_PAYMENT | PAYMENT_CHANNEL | CLOSED |
| REC003 | REC003  | PAYMENT_LEDGER      | PAYMENT          | LEDGER          | CLOSED |
| REC004 | REC004  | GL_SUBLEDGER        | GENERAL_LEDGER   | SUBLEDGER       | CLOSED |

假设业务日期为 2026-12-01，币种为 PHP。

每个任务的统计数据：

| task_no | total_count | matched_count | unmatched_count |
| ------- | ----------- | ------------- | --------------- |
| REC001  | 1           | 1             | 0               |
| REC002  | 2           | 2             | 0               |
| REC003  | 2           | 2             | 0               |
| REC004  | 5           | 5             | 0               |

说明：

- REC001 核对 L001 的累计已还本金。
- REC002 核对放款和还款两笔支付单。
- REC003 核对两笔成功支付对应的放款、还款账务交易。
- REC004 核对五个科目的总账余额和明细账户余额。

## **14.2 reconciliation_record**

以 `PAYMENT_LEDGER` 为例：

| id    | task_id | side   | business_key | amount_minor | transaction_status |
| ----- | ------- | ------ | ------------ | ------------ | ------------------ |
| RR001 | REC003  | SOURCE | PAY_DIS001   | 1,000,000    | SUCCESS            |
| RR002 | REC003  | TARGET | PAY_DIS001   | 1,000,000    | POSTED             |
| RR003 | REC003  | SOURCE | PAY_REP001   | 95,333       | SUCCESS            |
| RR004 | REC003  | TARGET | PAY_REP001   | 95,333       | POSTED             |

这里的 SOURCE 是支付系统数据，TARGET 是账本系统数据。

注意：支付状态 SUCCESS 和账本状态 POSTED 并不是同一个状态，只需要确认业务金额和入账关系正确。

## **14.3 reconciliation_diff**

正常情况下，本次四类对账均没有差异：

```
REC001 -> 0 diffs
REC002 -> 0 diffs
REC003 -> 0 diffs
REC004 -> 0 diffs
```

因此没有必要生成差异处理记录。

如果发生支付成功但账本缺失，则可能出现：

| id    | task_id | business_id | diff_type         | source_amount_minor | target_amount_minor | diff_status |
| ----- | ------- | ----------- | ----------------- | ------------------- | ------------------- | ----------- |
| RD001 | REC003  | PAY_REP001  | MISSING_IN_TARGET | 95,333              | NULL                | OPEN        |

自动补记账成功后：

| 字段                   | 值                |
| -------------------- | ---------------- |
| diff_status          | AUTO_RESOLVED    |
| resolution_type      | AUTO_POST_LEDGER |
| resolution_reference | PAY_REP001       |
| resolved_at          | 修复完成时间           |

## **14.4 reconciliation_resolution**

差异处理审计：

| 字段              | 示例值              |
| --------------- | ---------------- |
| id              | RES001           |
| diff_id         | RD001            |
| resolution_type | AUTO_POST_LEDGER |
| operated_by     | SYSTEM           |
| before_data     | 账本不存在对应交易        |
| after_data      | 已生成 LT003        |
| reason          | 支付成功但账本缺失        |

这样可以追溯：谁处理的、处理前是什么状态、处理后是什么状态、为什么处理。

# **十五、用 SQL 查询还款后完整数据**

上面的表关联起来以后，可以通过 SQL 追踪一笔贷款的完整状态。

### **15.1 查询贷款、额度、还款计划**

```
SELECT
    l.loan_no,
    l.principal_minor,
    l.outstanding_principal_minor,
    l.accrued_interest_minor,
    l.status,

    ca.credit_limit_minor,
    ca.available_minor,
    ca.frozen_minor,
    ca.used_minor,

    rs.installment_no,
    rs.principal_due_minor,
    rs.interest_due_minor,
    rs.fee_due_minor,
    rs.principal_paid_minor,
    rs.interest_paid_minor,
    rs.fee_paid_minor,
    rs.status AS schedule_status

FROM loan l

JOIN credit_account ca
    ON ca.id = l.credit_account_id

JOIN repayment_schedule rs
    ON rs.loan_id = l.id

WHERE l.id = 'L001'

ORDER BY rs.installment_no;
```

这个 SQL 可以看到：

- 原始借款本金。
- 剩余本金。
- 已计提未收利息。
- 当前授信余额。
- 每一期应还、已还金额。

### **15.2 查询支付单与还款分配**

```
SELECT
    p.payment_no,
    p.amount_minor,
    p.status AS payment_status,

    r.repayment_no,
    r.principal_minor,
    r.interest_minor,
    r.fee_minor,
    r.status AS repayment_status,

    ra.component,
    ra.amount_minor AS allocation_amount

FROM payment_order p

JOIN repayment r
    ON r.payment_order_id = p.id

JOIN repayment_allocation ra
    ON ra.repayment_id = r.id

WHERE p.payment_no = 'PAY_REP001';
```

可以确认：

支付 953.33 PHP，分配到本金 833.33、利息 100、手续费 20。

### **15.3 查询完整会计分录**

```
SELECT
    lt.transaction_no,
    lt.business_type,
    lt.business_id,
    lt.status AS transaction_status,

    la.account_code,
    la.account_name,

    le.direction,
    le.amount_minor,
    le.currency

FROM ledger_transaction lt

JOIN ledger_entry le
    ON le.transaction_id = lt.id

JOIN ledger_account la
    ON la.id = le.account_id

WHERE lt.business_id IN (
    'PAY_DIS001',
    'IA001',
    'PAY_REP001'
)

ORDER BY
    lt.created_at,
    le.id;
```

这个 SQL 是排查资金问题最重要的查询之一。

### **15.4 查询总账和明细账是否一致**

```
SELECT
    gl.account_code,
    gl.currency,
    gl.balance_minor AS gl_balance,

    COALESCE(SUM(lab.balance_minor), 0)
        AS subledger_balance

FROM gl_control_balance gl

LEFT JOIN ledger_account la
    ON la.account_code = gl.account_code
   AND la.currency = gl.currency

LEFT JOIN ledger_account_balance lab
    ON lab.account_id = la.id

GROUP BY
    gl.account_code,
    gl.currency,
    gl.balance_minor

HAVING
    gl.balance_minor <>
    COALESCE(SUM(lab.balance_minor), 0);
```

如果查询没有返回记录，说明本次查询范围内总账与明细账余额一致。

实际执行还需要确保账户归属范围、币种、账户状态以及期初余额处理一致。

# **十六、完整数据变化总览**

最后把本次业务的核心数据串起来。

## **Juan 的贷款生命周期**

1. **开立账户**

   `customer C001`

   `credit_account CA001`

   总额度 ₱20,000
2. **申请贷款**

   `loan_application LA001`

   `loan L001`

   申请 ₱10,000，冻结额度 ₱10,000
3. **放款成功**

   `payment_order PO001`

   `ledger_transaction LT001`

   应收本金 +₱10,000，银行存款 -₱10,000
4. **利息计提**

   `interest_accrual IA001`

   `ledger_transaction LT002`

   应收利息 +₱60，利息收入 +₱60
5. **第一期还款**

   `payment_order PO002`

   `repayment RP001`

   `repayment_allocation RPA001~003`

   实际支付 ₱953.33，本金 ₱833.33，利息 ₱100，手续费 ₱20
6. **更新账本**

   `ledger_transaction LT003`

   `ledger_entry E005~E009`

   银行存款增加，应收本金和应收利息减少，收入增加
7. **对账完成**

   `reconciliation_task REC001~004`

   全部 CLOSED

   贷款还款、支付渠道、支付账本、总账明细账一致

## **十七、面试中建议重点掌握的数据库设计问题**

结合这个仓库，我认为最值得深入的不是记住每张表，而是能够回答以下五个问题：

| 面试问题                                                 | 需要掌握的关键点         |
| ---------------------------------------------------- | ---------------- |
| 为什么 Loan 和 Ledger 分开？                                | 业务状态与会计事实分离      |
| 为什么同时存在 repayment 和 repayment_allocation？            | 汇总记录与分配明细分离      |
| 为什么 credit_operation 和 ledger_entry 都要记录？            | 授信额度变化不等于资金变化    |
| 为什么账本要有 ledger_account_balance 和 gl_control_balance？ | 明细余额投影与总账控制      |
| 支付成功、账本失败怎么办？                                        | 幂等补记账、最终一致性、对账修复 |

**特别建议你把这三个数据库关系记牢：**

1. `payment_order → repayment → repayment_allocation`：解决用户的钱到底还了什么。
2. `ledger_transaction → ledger_entry → ledger_account_balance`：解决钱在会计上如何变化。
3. `reconciliation_task → reconciliation_diff → reconciliation_resolution`：解决不同系统的数据如何验证和修复。

这三条链路合在一起，才构成一个完整的消费信贷资金闭环。

参考源码：[完整数据库模型 schema-model.sql](https://github.com/Donaldhan/loan-demo/blob/main/app/src/main/resources/db/schema-model.sql?utm_source=chatgpt.com)。