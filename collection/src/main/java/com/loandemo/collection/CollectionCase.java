package com.loandemo.collection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "collection_case",
        uniqueConstraints = @UniqueConstraint(name = "uk_collection_loan", columnNames = "loan_id"))
@Getter
@NoArgsConstructor
public class CollectionCase {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "loan_id", nullable = false, length = 64)
    private String loanId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "overdue_days", nullable = false)
    private int overdueDays;

    @Column(name = "overdue_amount_minor", nullable = false)
    private long overdueAmountMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CollectionStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static CollectionCase open(String id,
                                      String loanId,
                                      String customerId,
                                      int overdueDays,
                                      long overdueAmountMinor,
                                      Instant now) {
        CollectionCase collectionCase = new CollectionCase();
        collectionCase.id = id;
        collectionCase.loanId = loanId;
        collectionCase.customerId = customerId;
        collectionCase.overdueDays = overdueDays;
        collectionCase.overdueAmountMinor = overdueAmountMinor;
        collectionCase.status = CollectionStatus.OPEN;
        collectionCase.createdAt = now;
        collectionCase.updatedAt = now;
        return collectionCase;
    }

    public void update(int overdueDays, long overdueAmountMinor, Instant now) {
        this.overdueDays = overdueDays;
        this.overdueAmountMinor = overdueAmountMinor;
        this.status = overdueDays > 0 ? CollectionStatus.OPEN : CollectionStatus.CLOSED;
        this.updatedAt = now;
    }
}
