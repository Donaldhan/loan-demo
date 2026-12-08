package com.loandemo.app.web;

import com.loandemo.common.money.Currencies;
import com.loandemo.common.time.BusinessClock;
import com.loandemo.reconciliation.ReconciliationDiff;
import com.loandemo.reconciliation.ReconciliationRecord;
import com.loandemo.reconciliation.ReconciliationRecordRepository;
import com.loandemo.reconciliation.ReconciliationDiffRepository;
import com.loandemo.reconciliation.ReconciliationService;
import com.loandemo.reconciliation.ReconciliationTask;
import com.loandemo.reconciliation.ReconciliationTaskRepository;
import com.loandemo.reconciliation.ReconciliationType;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;
    private final ReconciliationTaskRepository taskRepository;
    private final ReconciliationDiffRepository diffRepository;
    private final ReconciliationRecordRepository recordRepository;
    private final BusinessClock businessClock;

    public ReconciliationController(ReconciliationService reconciliationService,
                                    ReconciliationTaskRepository taskRepository,
                                    ReconciliationDiffRepository diffRepository,
                                    ReconciliationRecordRepository recordRepository,
                                    BusinessClock businessClock) {
        this.reconciliationService = reconciliationService;
        this.taskRepository = taskRepository;
        this.diffRepository = diffRepository;
        this.recordRepository = recordRepository;
        this.businessClock = businessClock;
    }

    /**
     * 触发指定类型对账
     * @param request
     * @return
     */
    @PostMapping("/tasks")
    public ReconciliationTask run(@RequestBody RunReconciliationRequest request) {
        String currency = request.currency() == null ? Currencies.PHP : request.currency();
        LocalDate businessDate = request.businessDate() == null ? businessClock.businessDate() : request.businessDate();
        return reconciliationService.run(request.type(), businessDate, currency);
    }

    /**
     * 触发四类对账
     * @param businessDate
     * @param currency
     * @return
     */
    @PostMapping("/tasks/run-all")
    public List<ReconciliationTask> runAll(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDate,
            @RequestParam(required = false) String currency) {
        LocalDate date = businessDate == null ? businessClock.businessDate() : businessDate;
        return reconciliationService.runAll(date, currency == null ? Currencies.PHP : currency);
    }

    @GetMapping("/tasks/{taskId}")
    public ReconciliationTask get(@PathVariable String taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("task not found: " + taskId));
    }

    @GetMapping("/tasks/{taskId}/diffs")
    public List<ReconciliationDiff> diffs(@PathVariable String taskId) {
        return diffRepository.findByTaskId(taskId);
    }

    @GetMapping("/tasks/{taskId}/records")
    public List<ReconciliationRecord> records(@PathVariable String taskId) {
        return recordRepository.findByTaskId(taskId);
    }

    /**
     * 重跑并复核
     * @param taskId
     * @return
     */
    @PostMapping("/tasks/{taskId}/rerun")
    public ReconciliationTask rerun(@PathVariable String taskId) {
        return reconciliationService.rerun(taskId);
    }

    public record RunReconciliationRequest(ReconciliationType type,
                                           LocalDate businessDate,
                                           String currency) {
    }
}
