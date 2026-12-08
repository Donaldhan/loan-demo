package com.loandemo.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 支付单：放款和还款共用。biz_type + biz_id 唯一，保证同一业务只创建一笔支付。
 */
@Entity
@Table(name = "payment_order",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_payment_no", columnNames = "payment_no"),
                @UniqueConstraint(name = "uk_payment_biz", columnNames = {"biz_type", "biz_id"})
        },
        indexes = @Index(name = "idx_payment_customer", columnList = "customer_id"))
@Getter
@NoArgsConstructor
public class PaymentOrder {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "payment_no", nullable = false, length = 32)
    private String paymentNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "biz_type", nullable = false, length = 16)
    private PaymentBizType bizType;

    @Column(name = "biz_id", nullable = false, length = 64)
    private String bizId;

    @Column(name = "loan_id", length = 64)
    private String loanId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "payment_channel", nullable = false, length = 32)
    private String channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PaymentStatus status;

    @Column(name = "channel_trade_no", length = 64)
    private String channelTradeNo;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    public static PaymentOrder create(String id,
                                      String paymentNo,
                                      PaymentBizType bizType,
                                      String bizId,
                                      String loanId,
                                      String customerId,
                                      long amountMinor,
                                      String currency,
                                      String channel,
                                      Instant now) {
        PaymentOrder order = new PaymentOrder();
        order.id = id;
        order.paymentNo = paymentNo;
        order.bizType = bizType;
        order.bizId = bizId;
        order.loanId = loanId;
        order.customerId = customerId;
        order.amountMinor = amountMinor;
        order.currency = currency;
        order.channel = channel;
        order.status = PaymentStatus.CREATED;
        order.createdAt = now;
        order.updatedAt = now;
        return order;
    }

    public void markRequested(Instant now) {
        this.status = PaymentStatus.REQUESTED;
        this.updatedAt = now;
    }

    public void markSuccess(String channelTradeNo, Instant now) {
        this.status = PaymentStatus.SUCCESS;
        this.channelTradeNo = channelTradeNo;
        this.failureReason = null;
        this.updatedAt = now;
    }

    public void markFailed(String reason, Instant now) {
        this.status = PaymentStatus.FAILED;
        this.failureReason = reason;
        this.updatedAt = now;
    }

    /**
     * 支付超时进入 UNKNOWN，不能直接认定失败，必须查询渠道。
     */
    public void markUnknown(Instant now) {
        this.status = PaymentStatus.UNKNOWN;
        this.updatedAt = now;
    }
}
