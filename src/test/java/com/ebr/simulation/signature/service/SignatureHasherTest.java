package com.ebr.simulation.signature.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ebr.simulation.batch.entity.Batch;
import com.ebr.simulation.batch.entity.BatchStatus;
import com.ebr.simulation.batch.entity.BatchStepRecord;
import com.ebr.simulation.deviation.entity.Deviation;
import com.ebr.simulation.measurement.entity.Measurement;
import com.ebr.simulation.measurement.entity.MeasurementResult;
import com.ebr.simulation.measurement.repository.MeasurementRepository;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.MasterStep;
import com.ebr.simulation.recipe.entity.RecipeStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SignatureHasherTest {

    private final UUID userId = UUID.randomUUID();
    private final Instant fixed = Instant.parse("2026-01-01T10:00:00Z");

    private MeasurementRepository measurementRepository;
    private SignatureHasher hasher;
    private Batch batch;

    @BeforeEach
    void setUp() {
        measurementRepository = mock(MeasurementRepository.class);
        hasher = new SignatureHasher(measurementRepository);
        batch = batch();
        when(measurementRepository.findAllByBatchId(batch.getId())).thenReturn(List.of());
    }

    @Test
    void hashIsDeterministicAndSha256Hex() {
        String first = hasher.hashBatch(batch);
        String second = hasher.hashBatch(batch);

        assertEquals(first, second);
        assertTrue(first.matches("^[0-9a-f]{64}$"));
    }

    @Test
    void measurementCorrectionChangesTheBatchHash() {
        BatchStepRecord step = batch.getStepRecords().get(0);
        Measurement original = measurement(step, "510", MeasurementResult.OUT_OF_LIMITS, null, null);
        when(measurementRepository.findAllByBatchId(batch.getId())).thenReturn(List.of(original));
        String before = hasher.hashBatch(batch);

        Measurement correction = measurement(
                step, "500", MeasurementResult.WITHIN_LIMITS, original.getId(), "Scale was not tared");
        when(measurementRepository.findAllByBatchId(batch.getId())).thenReturn(List.of(original, correction));
        String after = hasher.hashBatch(batch);

        assertNotEquals(before, after);
    }

    @Test
    void batchStatusChangeDoesNotChangeTheHash() {
        String pending = hasher.hashBatch(batch);

        batch.changeStatus(BatchStatus.RELEASED);

        assertEquals(pending, hasher.hashBatch(batch));
    }

    @Test
    void closingADeviationChangesItsHash() {
        Deviation deviation = new Deviation(UUID.randomUUID(), batch.getId(), 1, UUID.randomUUID(), userId, fixed);
        String open = hasher.hashDeviation(deviation);

        deviation.close(userId, fixed.plusSeconds(60), "Investigated");

        assertNotEquals(open, hasher.hashDeviation(deviation));
    }

    private Batch batch() {
        MasterRecipe recipe = new MasterRecipe(
                UUID.randomUUID(), "Paracetamol 500 mg Tablet", 1, RecipeStatus.DRAFT, userId, fixed);
        recipe.addStep(new MasterStep(UUID.randomUUID(), recipe, 1, "Weigh", true, "Tablet weight", "mg",
                new BigDecimal("495"), new BigDecimal("505"), userId, fixed));
        recipe.approve(userId, fixed);
        Batch b = new Batch(UUID.randomUUID(), "LOT-001", recipe, BatchStatus.PENDING_REVIEW, userId, fixed);
        recipe.getSteps().forEach(s -> b.addStepRecord(new BatchStepRecord(UUID.randomUUID(), b, s)));
        b.getStepRecords().forEach(r -> r.complete(userId, fixed));
        return b;
    }

    private Measurement measurement(
            BatchStepRecord step, String value, MeasurementResult result, UUID corrects, String reason) {
        return new Measurement(UUID.randomUUID(), step, new BigDecimal(value), "mg", result,
                corrects, reason, userId, fixed);
    }
}