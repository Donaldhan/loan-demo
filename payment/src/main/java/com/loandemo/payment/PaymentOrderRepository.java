package com.loandemo.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, String> {

    Optional<PaymentOrder> findByPaymentNo(String paymentNo);

    Optional<PaymentOrder> findByBizTypeAndBizId(PaymentBizType bizType, String bizId);

    List<PaymentOrder> findByStatus(PaymentStatus status);
}
