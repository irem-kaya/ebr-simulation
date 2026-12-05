package com.ebr.simulation.batch.entity;

import com.ebr.simulation.recipe.entity.MasterRecipe;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "batches")
public class Batch {

    @Id
    private UUID id;

    @Column(name = "lot_number", nullable = false, length = 60)
    private String lotNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id", nullable = false)
    private MasterRecipe recipe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BatchStatus status;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "batch", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("stepNumber ASC")
    private List<BatchStepRecord> stepRecords = new ArrayList<>();

    protected Batch() {
    }

    public Batch(
            UUID id,
            String lotNumber,
            MasterRecipe recipe,
            BatchStatus status,
            UUID createdBy,
            Instant createdAt
    ) {
        this.id = id;
        this.lotNumber = lotNumber;
        this.recipe = recipe;
        this.status = status;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getLotNumber() {
        return lotNumber;
    }

    public MasterRecipe getRecipe() {
        return recipe;
    }

    public BatchStatus getStatus() {
        return status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<BatchStepRecord> getStepRecords() {
        return stepRecords;
    }

    public void addStepRecord(BatchStepRecord stepRecord) {
        this.stepRecords.add(stepRecord);
    }

    public void changeStatus(BatchStatus newStatus) {
        this.status = newStatus;
    }

    public boolean allStepsCompleted() {
        return !stepRecords.isEmpty() && stepRecords.stream().allMatch(BatchStepRecord::isCompleted);
    }
}