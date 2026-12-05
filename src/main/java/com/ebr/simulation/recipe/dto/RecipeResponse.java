package com.ebr.simulation.recipe.dto;

import com.ebr.simulation.recipe.entity.RecipeStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RecipeResponse(
        UUID id,
        String productName,
        int version,
        RecipeStatus status,
        UUID createdBy,
        Instant createdAt,
        UUID approvedBy,
        Instant approvedAt,
        List<RecipeStepResponse> steps
) {
}
