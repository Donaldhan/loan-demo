package com.loandemo.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LedgerTransactionRepository extends JpaRepository<LedgerTransaction, String> {

    Optional<LedgerTransaction> findByIdempotencyKey(String idempotencyKey);

    List<LedgerTransaction> findByBusinessTypeAndBusinessId(String businessType, String businessId);

    Optional<LedgerTransaction> findByReversalOfTransactionId(String reversalOfTransactionId);
}
