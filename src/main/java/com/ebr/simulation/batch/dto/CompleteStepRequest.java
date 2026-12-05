package com.ebr.simulation.batch.dto;

import java.math.BigDecimal;

/** measuredValue is required only for steps that require a measurement. */
public record CompleteStepRequest(BigDecimal measuredValue) {
}