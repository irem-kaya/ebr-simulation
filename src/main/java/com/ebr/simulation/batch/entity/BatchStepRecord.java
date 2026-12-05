package com.ebr.simulation.batch.entity;

import com.ebr.simulation.recipe.entity.MasterStep;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "batch_step_records")
public class BatchStepRecord {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "master_step_id", nullable = false)
    private MasterStep masterStep;

    @Column(name = "step_number", nullable = false)
    private int stepNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StepStatus status;

    @Column(name = "completed_by")
    private UUID completedBy;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected BatchStepRecord() {
    }

    public BatchStepRecord(UUID id, Batch batch, MasterStep masterStep) {
        this.id = id;
        this.batch = batch;
        this.masterStep = masterStep;
        this.stepNumber = masterStep.getStepNumber();
        this.status = StepStatus.PENDING;
    }

    public UUID getId() {
        return id;
    }

    public Batch getBatch() {
        return batch;
    }

    public MasterStep getMasterStep() {
        return masterStep;
    }

    public int getStepNumber() {
        return stepNumber;
    }

    public StepStatus getStatus() {
        return status;
    }

    public UUID getCompletedBy() {
        return completedBy;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public boolean isCompleted() {
        return status == StepStatus.COMPLETED;
    }

    public void complete(UUID completedBy, Instant completedAt) {
        this.status = StepStatus.COMPLETED;
        this.completedBy = completedBy;
        this.completedAt = completedAt;
    }
}