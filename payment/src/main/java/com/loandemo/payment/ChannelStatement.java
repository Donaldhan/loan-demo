package com.loandemo.payment;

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
import java.time.LocalDate;

/**
 * 模拟支付渠道的结算流水，等价于生产环境从渠道下载的对账文件。
 */
@Entity
@Table(name = "channel_statement",
        uniqueConstraints = @UniqueConstraint(name = "uk_statement_trade_no", columnNames = "channel_trade_no"),
        indexes = @Index(name = "idx_statement_payment", columnList = "payment_no"))
@Getter
@NoArgsConstructor
public class ChannelStatement {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "channel_trade_no", nullable = false, length = 64)
    private String channelTradeNo;

    @Column(name = "payment_no", nullable = false, length = 32)
    private String paymentNo;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ChannelStatus status;

    @Column(name = "settled_at", nullable = false)
    private Instant settledAt;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static ChannelStatement create(String id,
                                          String channelTradeNo,
                                          String paymentNo,
                                          long amountMinor,
                                          String currency,
                                          ChannelStatus status,
                                          Instant settledAt,
                                          LocalDate businessDate) {
        ChannelStatement statement = new ChannelStatement();
        statement.id = id;
        statement.channelTradeNo = channelTradeNo;
        statement.paymentNo = paymentNo;
        statement.amountMinor = amountMinor;
        statement.currency = currency;
        statement.status = status;
        statement.settledAt = settledAt;
        statement.businessDate = businessDate;
        statement.createdAt = settledAt;
        return statement;
    }
}
