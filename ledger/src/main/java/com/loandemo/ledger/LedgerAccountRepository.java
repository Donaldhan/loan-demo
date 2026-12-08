package com.loandemo.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LedgerAccountRepository extends JpaRepository<LedgerAccount, String> {

    Optional<LedgerAccount> findByAccountCodeAndOwnerTypeAndOwnerIdAndCurrency(AccountCode accountCode,
                                                                               OwnerType ownerType,
                                                                               String ownerId,
                                                                               String currency);

    List<LedgerAccount> findByAccountCode(AccountCode accountCode);
}
