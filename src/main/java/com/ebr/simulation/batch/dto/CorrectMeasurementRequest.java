package com.ebr.simulation.batch.dto;

import java.math.BigDecimal;

public record CorrectMeasurementRequest(BigDecimal measuredValue, String reason) {
}