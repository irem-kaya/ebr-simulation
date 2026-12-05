package com.ebr.simulation.batch.dto;

import com.ebr.simulation.batch.entity.StepStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StepRecordResponse(
        int stepNumber,
        String instruction,
        boolean requiresMeasurement,
        String parameterName,
        String unit,
        BigDecimal lowerLimit,
        BigDecimal upperLimit,
        StepStatus status,
        UUID completedBy,
        Instant completedAt,
        List<MeasurementResponse> measurements
) {
}