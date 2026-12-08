package com.loandemo.repayment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 还款业务单。payment_order_id 唯一，保证同一笔支付只生成一次还款分配。
 */
@Entity
@Table(name = "repayment",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_repayment_no", columnNames = "repayment_no"),
                @UniqueConstraint(name = "uk_repayment_payment", columnNames = "payment_order_id")
        },
        indexes = @Index(name = "idx_repayment_loan", columnList = "loan_id"))
@Getter
@NoArgsConstructor
public class Repayment {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "repayment_no", nullable = false, length = 32)
    private String repaymentNo;

    @Column(name = "loan_id", nullable = false, length = 64)
    private String loanId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "payment_order_id", nullable = false, length = 64)
    private String paymentOrderId;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "principal_minor", nullable = false)
    private long principalMinor;

    @Column(name = "interest_minor", nullable = false)
    private long interestMinor;

    @Column(name = "fee_minor", nullable = false)
    private long feeMinor;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RepaymentStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static Repayment allocated(String id,
                                      String repaymentNo,
                                      String loanId,
                                      String customerId,
                                      String paymentOrderId,
                                      long amountMinor,
                                      long principalMinor,
                                      long interestMinor,
                                      long feeMinor,
                                      String currency,
                                      Instant now) {
        Repayment repayment = new Repayment();
        repayment.id = id;
        repayment.repaymentNo = repaymentNo;
        repayment.loanId = loanId;
        repayment.customerId = customerId;
        repayment.paymentOrderId = paymentOrderId;
        repayment.amountMinor = amountMinor;
        repayment.principalMinor = principalMinor;
        repayment.interestMinor = interestMinor;
        repayment.feeMinor = feeMinor;
        repayment.currency = currency;
        repayment.status = RepaymentStatus.ALLOCATED;
        repayment.createdAt = now;
        return repayment;
    }
}
