package com.loandemo.ledger;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LedgerAccountBalanceRepository extends JpaRepository<LedgerAccountBalance, String> {

    Optional<LedgerAccountBalance> findByAccountId(String accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from LedgerAccountBalance b where b.accountId = :accountId")
    Optional<LedgerAccountBalance> findByAccountIdForUpdate(@Param("accountId") String accountId);
}
