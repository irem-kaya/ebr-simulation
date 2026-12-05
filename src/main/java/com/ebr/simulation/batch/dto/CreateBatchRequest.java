package com.ebr.simulation.batch.dto;

import java.util.UUID;

public record CreateBatchRequest(UUID recipeId, String lotNumber) {
}