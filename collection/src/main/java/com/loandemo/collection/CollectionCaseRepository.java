package com.loandemo.collection;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CollectionCaseRepository extends JpaRepository<CollectionCase, String> {

    Optional<CollectionCase> findByLoanId(String loanId);
}
