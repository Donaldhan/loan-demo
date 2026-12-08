package com.loandemo.platform.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 消费幂等登记表。eventId + consumer 作为主键，数据库唯一约束兜底并发重复消费。
 */
@Entity
@Table(name = "processed_message")
@Getter
@NoArgsConstructor
public class ProcessedMessage {

    @Id
    @Column(length = 160)
    private String id;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "consumer", nullable = false, length = 64)
    private String consumer;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    public ProcessedMessage(String id, String eventId, String consumer, Instant processedAt) {
        this.id = id;
        this.eventId = eventId;
        this.consumer = consumer;
        this.processedAt = processedAt;
    }
}
