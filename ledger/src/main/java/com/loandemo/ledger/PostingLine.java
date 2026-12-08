package com.loandemo.ledger;

public record PostingLine(AccountCode accountCode, EntryDirection direction, long amountMinor) {

    public PostingLine {
        if (amountMinor <= 0) {
            throw new IllegalArgumentException("posting amount must be positive");
        }
    }

    public static PostingLine debit(AccountCode accountCode, long amountMinor) {
        return new PostingLine(accountCode, EntryDirection.DEBIT, amountMinor);
    }

    public static PostingLine credit(AccountCode accountCode, long amountMinor) {
        return new PostingLine(accountCode, EntryDirection.CREDIT, amountMinor);
    }
}
