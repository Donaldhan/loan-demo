package com.loandemo.ledger;

import java.time.Instant;
import java.util.List;

public record PostingCommand(
        String businessType,
        String businessId,
        String idempotencyKey,
        String currency,
        Instant effectiveAt,
        String customerId,
        String loanId,
        List<PostingLine> lines
) {

    public PostingCommand {
        lines = List.copyOf(lines);
    }

    public static PostingCommand of(String businessType,
                                    String businessId,
                                    String currency,
                                    Instant effectiveAt,
                                    String customerId,
                                    String loanId,
                                    List<PostingLine> lines) {
        return new PostingCommand(
                businessType,
                businessId,
                businessType + ":" + businessId,
                currency,
                effectiveAt,
                customerId,
                loanId,
                lines
        );
    }
}
