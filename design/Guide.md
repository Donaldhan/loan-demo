
# TODO
接入mysql 验证

# 借贷大致流程
1. 借贷：com.loandemo.app.web.LoanController.apply
2. 计息：com.loandemo.app.web.LoanController.accrue
3. 还款：com.loandemo.app.web.LoanController.repay
4. 对账


[README](/README.md)   
[信贷系统整体设计](./信贷系统整体设计.md)   
[信贷对账](./信贷对账.md)   
[schema-model](/app/src/main/resources/db/schema-model.sql)   
[借贷及还款产生的实际资金流](./借贷及还款产生的实际资金流.md)    
[借贷及还款对账产生的实际业务db数据](./借贷及还款对账产生的实际业务db数据.md)

## 借贷模型实例
[借贷模型](./table/借贷模型.md)

# 验证脚本
[验证脚本](/app/src/main/resources/test-script.md)

dbeaver 连接h2时，必须命令行连接，产生data/loandb.lock.db文件，在使用dbeaver连接；



# 对账


com.loandemo.app.web.ReconciliationController.run
com.loandemo.reconciliation.ReconciliationService.run
com.loandemo.reconciliation.ReconciliationService.execute

## 业务账对账：Loan 的已还本金 vs Repayment 的累计已还本金
com.loandemo.app.reconciliation.LoanRepaymentSnapshotAdapter

## 资金账对账：平台支付单 vs 渠道结算流水
com.loandemo.app.reconciliation.PaymentChannelSnapshotAdapter

## 会计账对账：支付成功单 vs 账本分录
com.loandemo.app.reconciliation.PaymentLedgerSnapshotAdapter

## 总分账对账：总账控制账户余额 vs 明细账户余额汇总
com.loandemo.app.reconciliation.GlSubledgerSnapshotAdapter

总账
com.loandemo.app.reconciliation.GlSubledgerSnapshotAdapter.collectSource

明细账
com.loandemo.app.reconciliation.GlSubledgerSnapshotAdapter.collectTarget


## 对账修复：
对账出现问题是，会尝试修复，修复边界如下：

* 自动修复边界：
* - 支付成功但账本缺失：补记账，绝不重新扣款/放款；
* - 平台支付状态 UNKNOWN 而渠道已成功：先查渠道再修状态并补记账；
* - 总账与明细账余额不一致：从分录重建余额投影。
* 其余差异一律进入人工审核。

com.loandemo.app.reconciliation.ReconciliationRepairAdapter


## 冲正
[](./冲销一笔已经入账的账务交易.md)
com.loandemo.ledger.LedgerService.reverse

## 重跑任务
重跑：重新采集并匹配；若本次无差异，则关闭原任务。
com.loandemo.app.web.ReconciliationController.rerun