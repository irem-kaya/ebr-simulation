package com.ebr.simulation.measurement.service;

import com.ebr.simulation.measurement.entity.MeasurementResult;
import java.math.BigDecimal;

/**
 * Compares a measured value with the acceptance limits of a master step.
 * Limits are inclusive. A missing limit means "no limit on that side".
 */
public final class LimitEvaluator {

    private LimitEvaluator() {
    }

    public static MeasurementResult evaluate(BigDecimal value, BigDecimal lowerLimit, BigDecimal upperLimit) {
        if (lowerLimit != null && value.compareTo(lowerLimit) < 0) {
            return MeasurementResult.OUT_OF_LIMITS;
        }
        if (upperLimit != null && value.compareTo(upperLimit) > 0) {
            return MeasurementResult.OUT_OF_LIMITS;
        }
        return MeasurementResult.WITHIN_LIMITS;
    }
}