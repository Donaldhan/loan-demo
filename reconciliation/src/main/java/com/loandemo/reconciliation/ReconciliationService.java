package com.loandemo.reconciliation;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    private final Map<ReconciliationType, ReconciliationSnapshotPort> ports;
    private final ReconciliationRepairPort repairPort;
    private final ReconciliationMatchingEngine matchingEngine;
    private final ReconciliationTaskRepository taskRepository;
    private final ReconciliationRecordRepository recordRepository;
    private final ReconciliationDiffRepository diffRepository;
    private final ReconciliationResolutionRepository resolutionRepository;
    private final BusinessClock clock;

    public ReconciliationService(List<ReconciliationSnapshotPort> snapshotPorts,
                                 ReconciliationRepairPort repairPort,
                                 ReconciliationMatchingEngine matchingEngine,
                                 ReconciliationTaskRepository taskRepository,
                                 ReconciliationRecordRepository recordRepository,
                                 ReconciliationDiffRepository diffRepository,
                                 ReconciliationResolutionRepository resolutionRepository,
                                 BusinessClock clock) {
        this.ports = snapshotPorts.stream()
                .collect(Collectors.toMap(ReconciliationSnapshotPort::type, Function.identity()));
        this.repairPort = repairPort;
        this.matchingEngine = matchingEngine;
        this.taskRepository = taskRepository;
        this.recordRepository = recordRepository;
        this.diffRepository = diffRepository;
        this.resolutionRepository = resolutionRepository;
        this.clock = clock;
    }

    @Transactional
    public ReconciliationTask run(ReconciliationType type, LocalDate businessDate, String currency) {
        return execute(type, businessDate, currency);
    }

    @Transactional
    public List<ReconciliationTask> runAll(LocalDate businessDate, String currency) {
        List<ReconciliationTask> tasks = new ArrayList<>();
        for (ReconciliationType type : ReconciliationType.values()) {
            tasks.add(execute(type, businessDate, currency));
        }
        return tasks;
    }

    /**
     * 重跑：重新采集并匹配；若本次无差异，则关闭原任务。
     */
    @Transactional
    public ReconciliationTask rerun(String taskId) {
        ReconciliationTask original = taskRepository.findById(taskId)
                .orElseThrow(() -> new DomainException("RECONCILIATION_TASK_NOT_FOUND", "task not found: " + taskId));
        ReconciliationTask fresh = execute(
                original.getReconciliationType(), original.getBusinessDate(), original.getCurrency());
        if (fresh.getStatus() == ReconciliationTaskStatus.CLOSED
                && original.getStatus() != ReconciliationTaskStatus.CLOSED) {
            original.complete(ReconciliationTaskStatus.CLOSED,
                    fresh.getTotalCount(), fresh.getMatchedCount(), fresh.getUnmatchedCount(), clock.now());
            taskRepository.save(original);
        }
        return fresh;
    }

    private ReconciliationTask execute(ReconciliationType type, LocalDate businessDate, String currency) {
        Instant now = clock.now();
        ReconciliationTask task = taskRepository.save(ReconciliationTask.create(
                Ids.uuid(),
                Ids.businessNo("REC"),
                type,
                businessDate,
                currency,
                sourceSystem(type),
                targetSystem(type),
                now
        ));
        task.begin(now);
        taskRepository.save(task);

        try {
            ReconciliationSnapshotPort port = portOf(type);
            task.startMatching();
            taskRepository.save(task);

            MatchResult result = collectAndPersist(task, port, businessDate, currency, now);
            if (result.diffs().isEmpty()) {
                task.complete(ReconciliationTaskStatus.CLOSED,
                        result.total(), result.matched(), result.unmatched(), clock.now());
                return taskRepository.save(task);
            }

            task.startResolving();
            taskRepository.save(task);

            List<ReconciliationDiff> openDiffs = diffRepository.findByTaskIdAndDiffStatus(task.getId(), DiffStatus.OPEN);
            Map<String, Attempt> attempts = attemptRepairs(type, openDiffs, currency);

            MatchResult after = matchingEngine.match(
                    port.collectSource(businessDate, currency),
                    port.collectTarget(businessDate, currency),
                    type
            );
            Set<String> remainingKeys = after.diffs().stream()
                    .map(diff -> diff.businessId() + "#" + diff.diffType())
                    .collect(Collectors.toCollection(TreeSet::new));

            for (ReconciliationDiff diff : openDiffs) {
                Attempt attempt = attempts.getOrDefault(diff.getId(), Attempt.manual("auto repair not supported"));
                String key = diff.getBusinessId() + "#" + diff.getDiffType();
                boolean stillPresent = remainingKeys.contains(key);
                ResolutionType resolutionType = resolutionType(type, diff.getDiffType());

                if (attempt.repaired() && !stillPresent) {
                    diff.markAutoResolved(resolutionType, attempt.detail(), clock.now());
                    saveResolution(diff, resolutionType, "repair success: " + attempt.detail(), now);
                } else if (!stillPresent) {
                    diff.markResolved(ResolutionType.MANUAL_FIX, "no longer detected on re-run", clock.now());
                    saveResolution(diff, ResolutionType.MANUAL_FIX, "no longer detected on re-run", now);
                } else {
                    diff.markManualReview(resolutionType, attempt.detail());
                    saveResolution(diff, resolutionType, "manual review: " + attempt.detail(), now);
                }
                diffRepository.save(diff);
            }

            boolean unresolved = after.unmatched() > 0
                    || diffRepository.existsByTaskIdAndDiffStatusIn(
                    task.getId(), List.of(DiffStatus.OPEN, DiffStatus.MANUAL_REVIEW));
            task.complete(
                    unresolved ? ReconciliationTaskStatus.DIFF_DETECTED : ReconciliationTaskStatus.CLOSED,
                    after.total(),
                    after.matched(),
                    after.unmatched(),
                    clock.now()
            );
            return taskRepository.save(task);
        } catch (RuntimeException e) {
            log.error("reconciliation {} failed", type, e);
            task.markFailed(clock.now());
            taskRepository.save(task);
            throw e;
        }
    }

    private MatchResult collectAndPersist(ReconciliationTask task,
                                          ReconciliationSnapshotPort port,
                                          LocalDate businessDate,
                                          String currency,
                                          Instant now) {
        List<SnapshotRow> sources = port.collectSource(businessDate, currency);
        List<SnapshotRow> targets = port.collectTarget(businessDate, currency);

        List<ReconciliationRecord> records = new ArrayList<>(sources.size() + targets.size());
        for (SnapshotRow row : sources) {
            records.add(ReconciliationRecord.create(Ids.uuid(), task.getId(), RecordSide.SOURCE, row));
        }
        for (SnapshotRow row : targets) {
            records.add(ReconciliationRecord.create(Ids.uuid(), task.getId(), RecordSide.TARGET, row));
        }
        recordRepository.saveAll(records);

        MatchResult result = matchingEngine.match(sources, targets, task.getReconciliationType());
        for (DiffCandidate candidate : result.diffs()) {
            diffRepository.save(ReconciliationDiff.open(Ids.uuid(), task.getId(), candidate, now));
        }
        return result;
    }

    private Map<String, Attempt> attemptRepairs(ReconciliationType type,
                                                List<ReconciliationDiff> diffs,
                                                String currency) {
        Map<String, Attempt> attempts = new HashMap<>();
        for (ReconciliationDiff diff : diffs) {
            if (!repairPort.supports(type, diff.getDiffType())) {
                attempts.put(diff.getId(), Attempt.manual("auto repair not supported"));
                continue;
            }
            RepairResult result = repairPort.repair(type, diff.getDiffType(), diff.getBusinessId(), currency);
            attempts.put(diff.getId(), new Attempt(result.repaired(), result.detail()));
        }
        return attempts;
    }

    private void saveResolution(ReconciliationDiff diff,
                                ResolutionType type,
                                String reason,
                                Instant now) {
        String before = "sourceAmount=" + diff.getSourceAmountMinor()
                + ",targetAmount=" + diff.getTargetAmountMinor()
                + ",sourceStatus=" + diff.getSourceStatus()
                + ",targetStatus=" + diff.getTargetStatus();
        resolutionRepository.save(ReconciliationResolution.create(
                Ids.uuid(),
                diff.getId(),
                type,
                "SYSTEM",
                before,
                "diffStatus=" + diff.getDiffStatus(),
                reason,
                now
        ));
    }

    private ResolutionType resolutionType(ReconciliationType type, DiffType diffType) {
        if (type == ReconciliationType.PAYMENT_LEDGER && diffType == DiffType.MISSING_IN_TARGET) {
            return ResolutionType.AUTO_POST_LEDGER;
        }
        if (type == ReconciliationType.PAYMENT_CHANNEL
                && (diffType == DiffType.STATUS_MISMATCH || diffType == DiffType.PENDING_RECONCILIATION)) {
            return ResolutionType.AUTO_FIX_STATUS;
        }
        if (type == ReconciliationType.GL_SUBLEDGER && diffType == DiffType.BALANCE_MISMATCH) {
            return ResolutionType.REBUILD_BALANCE;
        }
        return ResolutionType.MANUAL_FIX;
    }

    private ReconciliationSnapshotPort portOf(ReconciliationType type) {
        ReconciliationSnapshotPort port = ports.get(type);
        if (port == null) {
            throw new DomainException("RECONCILIATION_PORT_MISSING", "no snapshot port for " + type);
        }
        return port;
    }

    private String sourceSystem(ReconciliationType type) {
        return switch (type) {
            case LOAN_REPAYMENT -> "LOAN";
            case PAYMENT_CHANNEL -> "PLATFORM_PAYMENT";
            case PAYMENT_LEDGER -> "PAYMENT";
            case GL_SUBLEDGER -> "GENERAL_LEDGER";
        };
    }

    private String targetSystem(ReconciliationType type) {
        return switch (type) {
            case LOAN_REPAYMENT -> "REPAYMENT";
            case PAYMENT_CHANNEL -> "PAYMENT_CHANNEL";
            case PAYMENT_LEDGER -> "LEDGER";
            case GL_SUBLEDGER -> "SUBLEDGER";
        };
    }

    private record Attempt(boolean repaired, String detail) {
        static Attempt manual(String detail) {
            return new Attempt(false, detail);
        }
    }
}
