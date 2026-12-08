package com.loandemo.loan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "loan_application", indexes = @Index(name = "idx_loan_application_customer", columnList = "customer_id"))
@Getter
@NoArgsConstructor
public class LoanApplication {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "loan_id", nullable = false, length = 64)
    private String loanId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "requested_amount_minor", nullable = false)
    private long requestedAmountMinor;

    @Column(name = "term_months", nullable = false)
    private int termMonths;

    @Column(length = 255)
    private String purpose;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static LoanApplication submitted(String id,
                                            String loanId,
                                            String customerId,
                                            long requestedAmountMinor,
                                            int termMonths,
                                            String purpose,
                                            Instant now) {
        LoanApplication application = new LoanApplication();
        application.id = id;
        application.loanId = loanId;
        application.customerId = customerId;
        application.requestedAmountMinor = requestedAmountMinor;
        application.termMonths = termMonths;
        application.purpose = purpose;
        application.status = "SUBMITTED";
        application.createdAt = now;
        return application;
    }
}
