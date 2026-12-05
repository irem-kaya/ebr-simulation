package com.ebr.simulation.recipe.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record RecipeStepRequest(
        @NotNull @Min(1) Integer stepNumber,
        @NotBlank String instruction,
        @NotNull Boolean requiresMeasurement,
        String parameterName,
        String unit,
        BigDecimal lowerLimit,
        BigDecimal upperLimit
) {
}
