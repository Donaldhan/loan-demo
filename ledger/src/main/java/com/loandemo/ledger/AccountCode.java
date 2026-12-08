package com.loandemo.ledger;

/**
 * 会计科目定义。isSubLedger=true 的科目会按 loan_id 建立明细账户。
 */
public enum AccountCode {

    LOAN_PRINCIPAL_RECEIVABLE(AccountType.ASSET, NormalSide.DEBIT, true, "Loan Principal Receivable"),
    INTEREST_RECEIVABLE(AccountType.ASSET, NormalSide.DEBIT, true, "Interest Receivable"),
    CASH_BANK(AccountType.ASSET, NormalSide.DEBIT, false, "Cash / Bank"),
    PAYMENT_CLEARING(AccountType.ASSET, NormalSide.DEBIT, false, "Payment Clearing"),
    CUSTOMER_FUNDS_PAYABLE(AccountType.LIABILITY, NormalSide.CREDIT, false, "Customer Funds Payable"),
    INTEREST_INCOME(AccountType.REVENUE, NormalSide.CREDIT, false, "Interest Income"),
    FEE_INCOME(AccountType.REVENUE, NormalSide.CREDIT, false, "Fee Income"),
    SUSPENSE(AccountType.LIABILITY, NormalSide.CREDIT, false, "Suspense Account");

    private final AccountType accountType;
    private final NormalSide normalSide;
    private final boolean subLedger;
    private final String displayName;

    AccountCode(AccountType accountType, NormalSide normalSide, boolean subLedger, String displayName) {
        this.accountType = accountType;
        this.normalSide = normalSide;
        this.subLedger = subLedger;
        this.displayName = displayName;
    }

    public AccountType accountType() {
        return accountType;
    }

    public NormalSide normalSide() {
        return normalSide;
    }

    public boolean isSubLedger() {
        return subLedger;
    }

    public String displayName() {
        return displayName;
    }
}
