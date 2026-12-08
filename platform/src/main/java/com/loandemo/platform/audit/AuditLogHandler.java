package com.loandemo.platform.audit;

import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import com.loandemo.platform.outbox.DomainEventHandler;
import com.loandemo.platform.outbox.EventEnvelope;
import org.springframework.stereotype.Component;

/**
 * 订阅全部领域事件并落审计日志，演示 Outbox 之后的异步消费链路。
 */
@Component
public class AuditLogHandler implements DomainEventHandler {

    private final AuditLogRepository repository;
    private final BusinessClock clock;

    public AuditLogHandler(AuditLogRepository repository, BusinessClock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public String eventType() {
        return "*";
    }

    @Override
    public void handle(EventEnvelope event) {
        repository.save(new AuditLog(
                Ids.uuid(),
                event.eventId(),
                event.eventType(),
                event.aggregateType(),
                event.aggregateId(),
                event.payload() == null ? null : event.payload().toString(),
                clock.now()
        ));
    }
}
