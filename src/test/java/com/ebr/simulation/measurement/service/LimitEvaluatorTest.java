package com.ebr.simulation.measurement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ebr.simulation.measurement.entity.MeasurementResult;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class LimitEvaluatorTest {

    private static final BigDecimal LOWER = new BigDecimal("495");
    private static final BigDecimal UPPER = new BigDecimal("505");

    @Test
    void valueInsideLimitsIsWithinLimits() {
        assertEquals(MeasurementResult.WITHIN_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("500"), LOWER, UPPER));
    }

    @Test
    void valueBelowLowerLimitIsOutOfLimits() {
        assertEquals(MeasurementResult.OUT_OF_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("494.999"), LOWER, UPPER));
    }

    @Test
    void valueAboveUpperLimitIsOutOfLimits() {
        assertEquals(MeasurementResult.OUT_OF_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("505.001"), LOWER, UPPER));
    }

    @Test
    void limitsAreInclusive() {
        assertEquals(MeasurementResult.WITHIN_LIMITS, LimitEvaluator.evaluate(LOWER, LOWER, UPPER));
        assertEquals(MeasurementResult.WITHIN_LIMITS, LimitEvaluator.evaluate(UPPER, LOWER, UPPER));
    }

    @Test
    void scaleDoesNotMatterWhenComparing() {
        assertEquals(MeasurementResult.WITHIN_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("505.000000"), LOWER, new BigDecimal("505")));
    }

    @Test
    void missingLimitMeansNoLimitOnThatSide() {
        assertEquals(MeasurementResult.WITHIN_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("1000000"), LOWER, null));
        assertEquals(MeasurementResult.OUT_OF_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("1"), LOWER, null));
        assertEquals(MeasurementResult.WITHIN_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("-5"), null, UPPER));
    }

    @Test
    void noLimitsAtAllIsAlwaysWithinLimits() {
        assertEquals(MeasurementResult.WITHIN_LIMITS,
                LimitEvaluator.evaluate(new BigDecimal("42"), null, null));
    }
}