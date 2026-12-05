package com.ebr.simulation.deviation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Opened automatically when an OUT_OF_LIMITS measurement is recorded.
 * Correcting the measurement does not close it; only QA can close it, with a comment.
 */
@Entity
@Table(name = "deviations")
public class Deviation {

    @Id
    private UUID id;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "step_number", nullable = false)
    private int stepNumber;

    @Column(name = "measurement_id", nullable = false)
    private UUID measurementId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeviationStatus status;

    @Column(name = "opened_by", nullable = false)
    private UUID openedBy;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "closed_by")
    private UUID closedBy;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "closure_comment", length = 500)
    private String closureComment;

    protected Deviation() {
    }

    public Deviation(UUID id, UUID batchId, int stepNumber, UUID measurementId, UUID openedBy, Instant openedAt) {
        this.id = id;
        this.batchId = batchId;
        this.stepNumber = stepNumber;
        this.measurementId = measurementId;
        this.status = DeviationStatus.OPEN;
        this.openedBy = openedBy;
        this.openedAt = openedAt;
    }

    public void close(UUID userId, Instant at, String comment) {
        this.status = DeviationStatus.CLOSED;
        this.closedBy = userId;
        this.closedAt = at;
        this.closureComment = comment;
    }

    public boolean isOpen() { return status == DeviationStatus.OPEN; }
    public UUID getId() { return id; }
    public UUID getBatchId() { return batchId; }
    public int getStepNumber() { return stepNumber; }
    public UUID getMeasurementId() { return measurementId; }
    public DeviationStatus getStatus() { return status; }
    public UUID getOpenedBy() { return openedBy; }
    public Instant getOpenedAt() { return openedAt; }
    public UUID getClosedBy() { return closedBy; }
    public Instant getClosedAt() { return closedAt; }
    public String getClosureComment() { return closureComment; }
}