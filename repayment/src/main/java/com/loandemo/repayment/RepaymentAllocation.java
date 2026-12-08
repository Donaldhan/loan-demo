package com.loandemo.repayment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "repayment_allocation", indexes = @Index(name = "idx_allocation_repayment", columnList = "repayment_id"))
@Getter
@NoArgsConstructor
public class RepaymentAllocation {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "repayment_id", nullable = false, length = 64)
    private String repaymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AllocationComponent component;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static RepaymentAllocation create(String id,
                                             String repaymentId,
                                             AllocationComponent component,
                                             long amountMinor,
                                             Instant now) {
        RepaymentAllocation allocation = new RepaymentAllocation();
        allocation.id = id;
        allocation.repaymentId = repaymentId;
        allocation.component = component;
        allocation.amountMinor = amountMinor;
        allocation.createdAt = now;
        return allocation;
    }
}
