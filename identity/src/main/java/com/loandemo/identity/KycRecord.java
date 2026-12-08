package com.loandemo.identity;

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
@Table(name = "kyc_record", indexes = @Index(name = "idx_kyc_customer", columnList = "customer_id"))
@Getter
@NoArgsConstructor
public class KycRecord {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "id_type", nullable = false, length = 32)
    private String idType;

    @Column(name = "id_number_masked", nullable = false, length = 64)
    private String idNumberMasked;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private KycStatus status;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    public static KycRecord verified(String id, String customerId, String idType, String idNumberMasked, Instant now) {
        KycRecord record = new KycRecord();
        record.id = id;
        record.customerId = customerId;
        record.idType = idType;
        record.idNumberMasked = idNumberMasked;
        record.status = KycStatus.VERIFIED;
        record.submittedAt = now;
        record.verifiedAt = now;
        return record;
    }
}
