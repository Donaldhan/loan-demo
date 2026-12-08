package com.loandemo.platform.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loandemo.common.time.BusinessClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final OutboxEventRepository eventRepository;
    private final ProcessedMessageRepository processedRepository;
    private final List<DomainEventHandler> handlers;
    private final ObjectMapper objectMapper;
    private final BusinessClock clock;

    public OutboxDispatcher(OutboxEventRepository eventRepository,
                            ProcessedMessageRepository processedRepository,
                            List<DomainEventHandler> handlers,
                            ObjectMapper objectMapper,
                            BusinessClock clock) {
        this.eventRepository = eventRepository;
        this.processedRepository = processedRepository;
        this.handlers = handlers;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public void dispatch(String eventId) {
        OutboxEvent event = eventRepository.findByIdForUpdate(eventId).orElse(null);
        if (event == null || event.getStatus() == OutboxStatus.PUBLISHED) {
            return;
        }
        EventEnvelope envelope = toEnvelope(event);
        for (DomainEventHandler handler : handlers) {
            if (!"*".equals(handler.eventType()) && !handler.eventType().equals(event.getEventType())) {
                continue;
            }
            String consumer = handler.getClass().getSimpleName();
            String processedId = eventId + ":" + consumer;
            if (processedRepository.existsById(processedId)) {
                continue;
            }
            handler.handle(envelope);
            processedRepository.save(new ProcessedMessage(processedId, eventId, consumer, clock.now()));
        }
        event.markPublished(clock.now());
        eventRepository.save(event);
        log.debug("outbox event {} published", eventId);
    }

    private EventEnvelope toEnvelope(OutboxEvent event) {
        try {
            return new EventEnvelope(
                    event.getId(),
                    event.getEventType(),
                    event.getAggregateType(),
                    event.getAggregateId(),
                    event.getCreatedAt(),
                    objectMapper.readTree(event.getPayload())
            );
        } catch (Exception e) {
            throw new IllegalStateException("invalid outbox payload: " + event.getId(), e);
        }
    }
}
