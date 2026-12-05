package com.ebr.simulation.recipe.service;

import com.ebr.simulation.recipe.dto.RecipeResponse;
import com.ebr.simulation.recipe.dto.RecipeStepResponse;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.MasterStep;
import org.springframework.stereotype.Component;

@Component
public class RecipeMapper {

    public RecipeResponse toResponse(MasterRecipe recipe) {
        return new RecipeResponse(
                recipe.getId(),
                recipe.getProductName(),
                recipe.getVersion(),
                recipe.getStatus(),
                recipe.getCreatedBy(),
                recipe.getCreatedAt(),
                recipe.getApprovedBy(),
                recipe.getApprovedAt(),
                recipe.getSteps().stream().map(this::toStepResponse).toList()
        );
    }

    private RecipeStepResponse toStepResponse(MasterStep step) {
        return new RecipeStepResponse(
                step.getId(),
                step.getStepNumber(),
                step.getInstruction(),
                step.isRequiresMeasurement(),
                step.getParameterName(),
                step.getUnit(),
                step.getLowerLimit(),
                step.getUpperLimit()
        );
    }
}
