package com.loandemo.platform.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPoller {

    private static final Logger log = LoggerFactory.getLogger(OutboxPoller.class);

    private final OutboxEventRepository eventRepository;
    private final OutboxDispatcher dispatcher;

    public OutboxPoller(OutboxEventRepository eventRepository, OutboxDispatcher dispatcher) {
        this.eventRepository = eventRepository;
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${outbox.poll-interval-ms:1000}")
    public void poll() {
        for (OutboxEvent event : eventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.NEW)) {
            try {
                dispatcher.dispatch(event.getId());
            } catch (Exception e) {
                log.error("dispatch outbox event {} failed, will retry", event.getId(), e);
            }
        }
    }
}
