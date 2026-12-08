package com.loandemo.loan;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, String> {

    Optional<Loan> findByLoanNo(String loanNo);

    List<Loan> findByCustomerId(String customerId);
}
