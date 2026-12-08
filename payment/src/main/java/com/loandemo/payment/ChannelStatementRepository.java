package com.loandemo.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ChannelStatementRepository extends JpaRepository<ChannelStatement, String> {

    Optional<ChannelStatement> findByPaymentNo(String paymentNo);

    List<ChannelStatement> findByBusinessDate(LocalDate businessDate);
}
