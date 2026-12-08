package com.loandemo.platform.outbox;

public interface DomainEventHandler {

    /**
     * 返回 "*" 表示订阅全部事件。
     */
    String eventType();

    void handle(EventEnvelope event);
}
