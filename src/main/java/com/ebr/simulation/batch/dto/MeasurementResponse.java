package com.ebr.simulation.batch.dto;

import com.ebr.simulation.measurement.entity.MeasurementResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MeasurementResponse(
        UUID id,
        BigDecimal measuredValue,
        String unit,
        MeasurementResult result,
        UUID correctsMeasurementId,
        String correctionReason,
        UUID recordedBy,
        Instant recordedAt
) {
}