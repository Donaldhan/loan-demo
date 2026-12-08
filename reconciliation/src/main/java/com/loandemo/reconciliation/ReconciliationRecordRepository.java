package com.loandemo.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconciliationRecordRepository extends JpaRepository<ReconciliationRecord, String> {

    List<ReconciliationRecord> findByTaskId(String taskId);
}
