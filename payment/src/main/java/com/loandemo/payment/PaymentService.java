package com.loandemo.payment;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private static final String SIMULATED_CHANNEL = "SIMULATED";

    private final PaymentOrderRepository repository;
    private final PaymentChannelGateway gateway;
    private final BusinessClock clock;

    public PaymentService(PaymentOrderRepository repository,
                          PaymentChannelGateway gateway,
                          BusinessClock clock) {
        this.repository = repository;
        this.gateway = gateway;
        this.clock = clock;
    }

    /**
     * 创建支付单并请求渠道。同一 bizType + bizId 幂等返回已有支付单。
     */
    @Transactional
    public PaymentOrder request(PaymentBizType bizType,
                                String bizId,
                                String loanId,
                                String customerId,
                                long amountMinor,
                                String currency) {
        Optional<PaymentOrder> existing = repository.findByBizTypeAndBizId(bizType, bizId);
        if (existing.isPresent()) {
            return existing.get();
        }
        Instant now = clock.now();
        PaymentOrder order = repository.save(PaymentOrder.create(
                Ids.uuid(),
                Ids.businessNo("PAY"),
                bizType,
                bizId,
                loanId,
                customerId,
                amountMinor,
                currency,
                SIMULATED_CHANNEL,
                now
        ));
        order.markRequested(clock.now());

        try {
            ChannelResult result = gateway.pay(order.getPaymentNo(), amountMinor, currency);
            if (result.status() == ChannelStatus.SUCCESS) {
                order.markSuccess(result.channelTradeNo(), clock.now());
            } else if (result.status() == ChannelStatus.FAILED) {
                order.markFailed(result.message(), clock.now());
            } else {
                order.markUnknown(clock.now());
            }
        } catch (ChannelTimeoutException e) {
            order.markUnknown(clock.now());
        }
        return repository.save(order);
    }

    /**
     * 支付状态未知时查询渠道；只有渠道确认失败才允许重新发起。
     */
    @Transactional
    public PaymentOrder refreshFromChannel(String paymentNo) {
        PaymentOrder order = require(paymentNo);
        if (order.getStatus() == PaymentStatus.SUCCESS || order.getStatus() == PaymentStatus.FAILED) {
            return order;
        }
        ChannelResult result = gateway.query(paymentNo);
        if (result.status() == ChannelStatus.SUCCESS) {
            order.markSuccess(result.channelTradeNo(), clock.now());
        } else if (result.status() == ChannelStatus.FAILED) {
            order.markFailed(result.message(), clock.now());
        }
        return repository.save(order);
    }

    public PaymentOrder require(String paymentNo) {
        return repository.findByPaymentNo(paymentNo)
                .orElseThrow(() -> new DomainException("PAYMENT_NOT_FOUND", "payment not found: " + paymentNo));
    }

    public Optional<PaymentOrder> findByPaymentNo(String paymentNo) {
        return repository.findByPaymentNo(paymentNo);
    }

    public Optional<PaymentOrder> findByBiz(PaymentBizType bizType, String bizId) {
        return repository.findByBizTypeAndBizId(bizType, bizId);
    }

    public List<PaymentOrder> findAll() {
        return repository.findAll();
    }

    public List<PaymentOrder> findByStatus(PaymentStatus status) {
        return repository.findByStatus(status);
    }
}
