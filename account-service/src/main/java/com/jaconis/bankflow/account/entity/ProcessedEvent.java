package com.jaconis.bankflow.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "transfer_id", nullable = false, updatable = false)
    private UUID transferId;

    @Column(nullable = false, length = 20, updatable = false)
    private String result;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt = Instant.now();

    protected ProcessedEvent() {
    }

    public ProcessedEvent(UUID eventId, UUID transferId, String result) {
        this.eventId = eventId;
        this.transferId = transferId;
        this.result = result;
        this.processedAt = Instant.now();
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public String getResult() {
        return result;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
