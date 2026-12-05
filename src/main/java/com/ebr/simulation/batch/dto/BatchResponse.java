package com.ebr.simulation.batch.dto;

import com.ebr.simulation.batch.entity.BatchStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BatchResponse(
        UUID id,
        String lotNumber,
        UUID recipeId,
        String productName,
        int recipeVersion,
        BatchStatus status,
        UUID createdBy,
        Instant createdAt,
        List<StepRecordResponse> steps
) {
}