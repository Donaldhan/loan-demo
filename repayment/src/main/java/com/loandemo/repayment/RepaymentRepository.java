package com.loandemo.repayment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RepaymentRepository extends JpaRepository<Repayment, String> {

    Optional<Repayment> findByPaymentOrderId(String paymentOrderId);

    List<Repayment> findByLoanId(String loanId);
}
