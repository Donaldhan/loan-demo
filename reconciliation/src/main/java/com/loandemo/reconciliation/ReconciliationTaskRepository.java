package com.loandemo.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationTaskRepository extends JpaRepository<ReconciliationTask, String> {
}
