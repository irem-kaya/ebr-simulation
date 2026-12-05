package com.ebr.simulation.recipe.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record RecipeStepResponse(
        UUID id,
        int stepNumber,
        String instruction,
        boolean requiresMeasurement,
        String parameterName,
        String unit,
        BigDecimal lowerLimit,
        BigDecimal upperLimit
) {
}
