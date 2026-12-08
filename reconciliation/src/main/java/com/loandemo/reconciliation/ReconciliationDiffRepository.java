package com.loandemo.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ReconciliationDiffRepository extends JpaRepository<ReconciliationDiff, String> {

    List<ReconciliationDiff> findByTaskId(String taskId);

    List<ReconciliationDiff> findByTaskIdAndDiffStatus(String taskId, DiffStatus diffStatus);

    boolean existsByTaskIdAndDiffStatusIn(String taskId, Collection<DiffStatus> statuses);
}
