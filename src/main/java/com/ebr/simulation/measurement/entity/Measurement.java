package com.ebr.simulation.measurement.entity;

import com.ebr.simulation.batch.entity.BatchStepRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * A recorded measurement. Measurements are immutable (ALCOA+ "Original / Accurate"):
 * a correction is stored as a NEW row that references the original one.
 * The database also enforces this with a trigger (see changelog 005).
 */
@Entity
@Immutable
@Table(name = "measurements")
public class Measurement {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "step_record_id", nullable = false)
    private BatchStepRecord stepRecord;

    @Column(name = "measured_value", nullable = false, precision = 18, scale = 6)
    private BigDecimal measuredValue;

    @Column(nullable = false, length = 40)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeasurementResult result;

    @Column(name = "corrects_measurement_id")
    private UUID correctsMeasurementId;

    @Column(name = "correction_reason", length = 500)
    private String correctionReason;

    @Column(name = "recorded_by", nullable = false)
    private UUID recordedBy;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected Measurement() {
    }

    public Measurement(
            UUID id,
            BatchStepRecord stepRecord,
            BigDecimal measuredValue,
            String unit,
            MeasurementResult result,
            UUID correctsMeasurementId,
            String correctionReason,
            UUID recordedBy,
            Instant recordedAt
    ) {
        this.id = id;
        this.stepRecord = stepRecord;
        this.measuredValue = measuredValue;
        this.unit = unit;
        this.result = result;
        this.correctsMeasurementId = correctsMeasurementId;
        this.correctionReason = correctionReason;
        this.recordedBy = recordedBy;
        this.recordedAt = recordedAt;
    }

    public UUID getId() {
        return id;
    }

    public BatchStepRecord getStepRecord() {
        return stepRecord;
    }

    public BigDecimal getMeasuredValue() {
        return measuredValue;
    }

    public String getUnit() {
        return unit;
    }

    public MeasurementResult getResult() {
        return result;
    }

    public UUID getCorrectsMeasurementId() {
        return correctsMeasurementId;
    }

    public String getCorrectionReason() {
        return correctionReason;
    }

    public UUID getRecordedBy() {
        return recordedBy;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}