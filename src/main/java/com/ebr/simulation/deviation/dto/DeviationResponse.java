package com.ebr.simulation.deviation.dto;

import com.ebr.simulation.deviation.entity.Deviation;
import com.ebr.simulation.deviation.entity.DeviationStatus;
import java.time.Instant;
import java.util.UUID;

public record DeviationResponse(
        UUID id,
        UUID batchId,
        int stepNumber,
        UUID measurementId,
        DeviationStatus status,
        UUID openedBy,
        Instant openedAt,
        UUID closedBy,
        Instant closedAt,
        String closureComment
) {
    public static DeviationResponse from(Deviation d) {
        return new DeviationResponse(d.getId(), d.getBatchId(), d.getStepNumber(), d.getMeasurementId(),
                d.getStatus(), d.getOpenedBy(), d.getOpenedAt(), d.getClosedBy(), d.getClosedAt(),
                d.getClosureComment());
    }
}