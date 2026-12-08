package com.loandemo.platform.outbox;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

public record EventEnvelope(
        String eventId,
        String eventType,
        String aggregateType,
        String aggregateId,
        Instant occurredAt,
        JsonNode payload
) {
}
