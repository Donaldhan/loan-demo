package com.loandemo.contract;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ContractRepository extends JpaRepository<Contract, String> {

    Optional<Contract> findByLoanId(String loanId);
}
