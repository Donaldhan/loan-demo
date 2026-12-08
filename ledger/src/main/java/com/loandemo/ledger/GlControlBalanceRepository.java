package com.loandemo.ledger;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface GlControlBalanceRepository extends JpaRepository<GlControlBalance, String> {

    Optional<GlControlBalance> findByAccountCodeAndCurrency(AccountCode accountCode, String currency);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from GlControlBalance b where b.accountCode = :accountCode and b.currency = :currency")
    Optional<GlControlBalance> findByAccountCodeAndCurrencyForUpdate(@Param("accountCode") AccountCode accountCode,
                                                                    @Param("currency") String currency);
}
