package com.loandemo.credit;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface CreditAccountRepository extends JpaRepository<CreditAccount, String> {

    Optional<CreditAccount> findByCustomerId(String customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from CreditAccount a where a.id = :id")
    Optional<CreditAccount> findByIdForUpdate(@Param("id") String id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CreditAccount a
               set a.frozenMinor = a.frozenMinor + :amount,
                   a.availableMinor = a.availableMinor - :amount,
                   a.version = a.version + 1,
                   a.updatedAt = :now
             where a.id = :id
               and a.status = :active
               and a.availableMinor >= :amount
            """)
    int freeze(@Param("id") String id,
               @Param("amount") long amount,
               @Param("active") CreditAccountStatus active,
               @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CreditAccount a
               set a.frozenMinor = a.frozenMinor - :amount,
                   a.availableMinor = a.availableMinor + :amount,
                   a.version = a.version + 1,
                   a.updatedAt = :now
             where a.id = :id
               and a.frozenMinor >= :amount
            """)
    int release(@Param("id") String id, @Param("amount") long amount, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CreditAccount a
               set a.frozenMinor = a.frozenMinor - :amount,
                   a.usedMinor = a.usedMinor + :amount,
                   a.version = a.version + 1,
                   a.updatedAt = :now
             where a.id = :id
               and a.frozenMinor >= :amount
            """)
    int consume(@Param("id") String id, @Param("amount") long amount, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update CreditAccount a
               set a.usedMinor = a.usedMinor - :amount,
                   a.availableMinor = a.availableMinor + :amount,
                   a.version = a.version + 1,
                   a.updatedAt = :now
             where a.id = :id
               and a.usedMinor >= :amount
            """)
    int releaseUsed(@Param("id") String id, @Param("amount") long amount, @Param("now") Instant now);
}
