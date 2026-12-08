package com.loandemo.interest;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface InterestAccrualRepository extends JpaRepository<InterestAccrual, String> {

    Optional<InterestAccrual> findByLoanIdAndAccrualDate(String loanId, LocalDate accrualDate);

    List<InterestAccrual> findByLoanIdOrderByAccrualDateAsc(String loanId);
}
