package com.loandemo.platform.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class OutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;
    private final BusinessClock clock;

    public OutboxService(OutboxEventRepository repository, ObjectMapper objectMapper, BusinessClock clock) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void append(String aggregateType, String aggregateId, String eventType, Object payload) {
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new DomainException("EVENT_SERIALIZE_FAILED", "serialize event failed: " + e.getMessage());
        }
        Instant now = clock.now();
        repository.save(OutboxEvent.create(Ids.uuid(), aggregateType, aggregateId, eventType, json, now));
    }
}
