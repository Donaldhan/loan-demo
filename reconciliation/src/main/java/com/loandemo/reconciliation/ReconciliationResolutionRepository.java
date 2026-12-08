package com.loandemo.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconciliationResolutionRepository extends JpaRepository<ReconciliationResolution, String> {

    List<ReconciliationResolution> findByDiffId(String diffId);
}
