package com.ebr.simulation.recipe.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "master_steps")
public class MasterStep {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id", nullable = false)
    private MasterRecipe recipe;

    @Column(name = "step_number", nullable = false)
    private int stepNumber;

    @Column(nullable = false)
    private String instruction;

    @Column(name = "requires_measurement", nullable = false)
    private boolean requiresMeasurement;

    @Column(name = "parameter_name", length = 120)
    private String parameterName;

    @Column(length = 40)
    private String unit;

    @Column(name = "lower_limit", precision = 18, scale = 6)
    private BigDecimal lowerLimit;

    @Column(name = "upper_limit", precision = 18, scale = 6)
    private BigDecimal upperLimit;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MasterStep() {
    }

    public MasterStep(
            UUID id,
            MasterRecipe recipe,
            int stepNumber,
            String instruction,
            boolean requiresMeasurement,
            String parameterName,
            String unit,
            BigDecimal lowerLimit,
            BigDecimal upperLimit,
            UUID createdBy,
            Instant createdAt
    ) {
        this.id = id;
        this.recipe = recipe;
        this.stepNumber = stepNumber;
        this.instruction = instruction;
        this.requiresMeasurement = requiresMeasurement;
        this.parameterName = parameterName;
        this.unit = unit;
        this.lowerLimit = lowerLimit;
        this.upperLimit = upperLimit;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public MasterRecipe getRecipe() {
        return recipe;
    }

    public int getStepNumber() {
        return stepNumber;
    }

    public String getInstruction() {
        return instruction;
    }

    public boolean isRequiresMeasurement() {
        return requiresMeasurement;
    }

    public String getParameterName() {
        return parameterName;
    }

    public String getUnit() {
        return unit;
    }

    public BigDecimal getLowerLimit() {
        return lowerLimit;
    }

    public BigDecimal getUpperLimit() {
        return upperLimit;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
