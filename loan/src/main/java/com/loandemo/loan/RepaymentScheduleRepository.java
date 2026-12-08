package com.loandemo.loan;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RepaymentScheduleRepository extends JpaRepository<RepaymentSchedule, String> {

    List<RepaymentSchedule> findByLoanIdOrderByInstallmentNoAsc(String loanId);
}
