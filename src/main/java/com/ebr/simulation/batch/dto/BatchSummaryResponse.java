package com.ebr.simulation.batch.dto;

import com.ebr.simulation.batch.entity.BatchStatus;
import java.time.Instant;
import java.util.UUID;

public record BatchSummaryResponse(
        UUID id,
        String lotNumber,
        String productName,
        int recipeVersion,
        BatchStatus status,
        Instant createdAt
) {
}