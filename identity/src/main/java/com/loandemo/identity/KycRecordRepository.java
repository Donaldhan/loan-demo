package com.loandemo.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KycRecordRepository extends JpaRepository<KycRecord, String> {

    Optional<KycRecord> findTopByCustomerIdAndStatusOrderByVerifiedAtDesc(String customerId, KycStatus status);
}
