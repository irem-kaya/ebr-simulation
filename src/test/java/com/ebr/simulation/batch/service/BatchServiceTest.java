package com.ebr.simulation.batch.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.batch.dto.BatchResponse;
import com.ebr.simulation.batch.dto.CompleteStepRequest;
import com.ebr.simulation.batch.dto.CorrectMeasurementRequest;
import com.ebr.simulation.batch.dto.CreateBatchRequest;
import com.ebr.simulation.batch.entity.Batch;
import com.ebr.simulation.batch.entity.BatchStatus;
import com.ebr.simulation.batch.entity.BatchStepRecord;
import com.ebr.simulation.batch.repository.BatchRepository;
import com.ebr.simulation.common.exception.ApiException;
import com.ebr.simulation.common.security.CurrentUser;
import com.ebr.simulation.common.time.ServerClock;
import com.ebr.simulation.deviation.service.DeviationService;
import com.ebr.simulation.measurement.entity.Measurement;
import com.ebr.simulation.measurement.entity.MeasurementResult;
import com.ebr.simulation.measurement.repository.MeasurementRepository;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.MasterStep;
import com.ebr.simulation.recipe.entity.RecipeStatus;
import com.ebr.simulation.recipe.repository.MasterRecipeRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BatchServiceTest {

    @Mock
    private BatchRepository batchRepository;
    @Mock
    private MeasurementRepository measurementRepository;
    @Mock
    private MasterRecipeRepository recipeRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private DeviationService deviationService;

    private BatchService service;

    private final UUID userId = UUID.randomUUID();
    private final CurrentUser actor = new CurrentUser(userId, "operator1");

    @BeforeEach
    void setUp() {
        service = new BatchService(
                batchRepository,
                measurementRepository,
                recipeRepository,
                auditService,
                new ServerClock(),
                new BatchMapper(),
                deviationService
        );
        when(batchRepository.save(any(Batch.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ---------- batch creation ----------

    @Test
    void batchCannotBeCreatedFromDraftRecipe() {
        MasterRecipe draft = recipe(false);
        when(recipeRepository.findWithStepsById(draft.getId())).thenReturn(Optional.of(draft));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(new CreateBatchRequest(draft.getId(), "LOT-001"), actor));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(batchRepository, never()).save(any(Batch.class));
    }

    @Test
    void duplicateLotNumberIsRejected() {
        MasterRecipe approved = recipe(true);
        when(recipeRepository.findWithStepsById(approved.getId())).thenReturn(Optional.of(approved));
        when(batchRepository.existsByLotNumber("LOT-001")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(new CreateBatchRequest(approved.getId(), "LOT-001"), actor));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void batchFromApprovedRecipeGetsOneRecordPerStepAndIsAudited() {
        MasterRecipe approved = recipe(true);
        when(recipeRepository.findWithStepsById(approved.getId())).thenReturn(Optional.of(approved));

        BatchResponse response = service.create(new CreateBatchRequest(approved.getId(), " LOT-001 "), actor);

        assertEquals("LOT-001", response.lotNumber());
        assertEquals(BatchStatus.IN_PROGRESS, response.status());
        assertEquals(3, response.steps().size());
        verify(auditService).record(eq(userId), eq("BATCH_CREATED"), eq("BATCH"), any(), any(), any(), any());
    }

    // ---------- step execution ----------

    @Test
    void stepsMustBeExecutedInOrder() {
        Batch batch = batchFor(recipe(true));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.completeStep(batch.getId(), 2, new CompleteStepRequest(new BigDecimal("500")), actor));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(measurementRepository, never()).save(any(Measurement.class));
    }

    @Test
    void measurementStepWithoutValueIsRejected() {
        Batch batch = batchFor(recipe(true));
        service.completeStep(batch.getId(), 1, null, actor);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.completeStep(batch.getId(), 2, new CompleteStepRequest(null), actor));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void stepWithoutMeasurementRejectsAValue() {
        Batch batch = batchFor(recipe(true));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.completeStep(batch.getId(), 1, new CompleteStepRequest(new BigDecimal("1")), actor));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void outOfLimitMeasurementIsStoredAsOutOfLimits() {
        Batch batch = batchFor(recipe(true));
        service.completeStep(batch.getId(), 1, null, actor);

        service.completeStep(batch.getId(), 2, new CompleteStepRequest(new BigDecimal("510")), actor);

        ArgumentCaptor<Measurement> captor = ArgumentCaptor.forClass(Measurement.class);
        verify(measurementRepository).save(captor.capture());
        assertEquals(MeasurementResult.OUT_OF_LIMITS, captor.getValue().getResult());
        assertEquals("mg", captor.getValue().getUnit());
        assertEquals(userId, captor.getValue().getRecordedBy());
    }

    @Test
    void withinLimitMeasurementIsStoredAsWithinLimits() {
        Batch batch = batchFor(recipe(true));
        service.completeStep(batch.getId(), 1, null, actor);

        service.completeStep(batch.getId(), 2, new CompleteStepRequest(new BigDecimal("500")), actor);

        ArgumentCaptor<Measurement> captor = ArgumentCaptor.forClass(Measurement.class);
        verify(measurementRepository).save(captor.capture());
        assertEquals(MeasurementResult.WITHIN_LIMITS, captor.getValue().getResult());
    }

    @Test
    void completingTheLastStepMovesBatchToPendingReview() {
        Batch batch = batchFor(recipe(true));

        service.completeStep(batch.getId(), 1, null, actor);
        service.completeStep(batch.getId(), 2, new CompleteStepRequest(new BigDecimal("500")), actor);
        assertEquals(BatchStatus.IN_PROGRESS, batch.getStatus());
        service.completeStep(batch.getId(), 3, null, actor);

        assertEquals(BatchStatus.PENDING_REVIEW, batch.getStatus());
        verify(auditService).record(eq(userId), eq("BATCH_STATUS_CHANGED"), eq("BATCH"), any(), any(), any(), any());
    }

    @Test
    void stepCannotBeCompletedTwice() {
        Batch batch = batchFor(recipe(true));
        service.completeStep(batch.getId(), 1, null, actor);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.completeStep(batch.getId(), 1, null, actor));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    // ---------- corrections ----------

    @Test
    void correctionWithoutReasonIsRejected() {
        Batch batch = batchFor(recipe(true));
        Measurement original = originalMeasurement(batch, "510");

        ApiException ex = assertThrows(ApiException.class,
                () -> service.correctMeasurement(batch.getId(), 2, original.getId(),
                        new CorrectMeasurementRequest(new BigDecimal("500"), "  "), actor));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(measurementRepository, never()).save(any(Measurement.class));
    }

    @Test
    void correctionCreatesNewMeasurementAndLeavesOriginalUntouched() {
        Batch batch = batchFor(recipe(true));
        Measurement original = originalMeasurement(batch, "510");
        String reason = "Scale was not tared";

        service.correctMeasurement(batch.getId(), 2, original.getId(),
                new CorrectMeasurementRequest(new BigDecimal("500"), reason), actor);

        ArgumentCaptor<Measurement> captor = ArgumentCaptor.forClass(Measurement.class);
        verify(measurementRepository).save(captor.capture());
        Measurement correction = captor.getValue();
        assertEquals(original.getId(), correction.getCorrectsMeasurementId());
        assertEquals(reason, correction.getCorrectionReason());
        assertEquals(MeasurementResult.WITHIN_LIMITS, correction.getResult());
        assertEquals(0, new BigDecimal("510").compareTo(original.getMeasuredValue()));
        assertEquals(MeasurementResult.OUT_OF_LIMITS, original.getResult());
        verify(auditService).record(
                eq(userId), eq("MEASUREMENT_CORRECTED"), eq("MEASUREMENT"), any(), any(), any(), eq(reason));
    }

    @Test
    void alreadyCorrectedMeasurementCannotBeCorrectedAgain() {
        Batch batch = batchFor(recipe(true));
        Measurement original = originalMeasurement(batch, "510");
        when(measurementRepository.existsByCorrectsMeasurementId(original.getId())).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.correctMeasurement(batch.getId(), 2, original.getId(),
                        new CorrectMeasurementRequest(new BigDecimal("500"), "Re-weighed"), actor));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void measurementOfAnotherStepCannotBeCorrectedThroughThisStep() {
        Batch batch = batchFor(recipe(true));
        Measurement original = originalMeasurement(batch, "510");

        ApiException ex = assertThrows(ApiException.class,
                () -> service.correctMeasurement(batch.getId(), 1, original.getId(),
                        new CorrectMeasurementRequest(new BigDecimal("500"), "Wrong step"), actor));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    // ---------- fixtures ----------

    private MasterRecipe recipe(boolean approved) {
        MasterRecipe recipe = new MasterRecipe(
                UUID.randomUUID(), "Paracetamol 500 mg Tablet", 1, RecipeStatus.DRAFT, userId, Instant.now());
        recipe.addStep(step(recipe, 1, false, null, null, null, null));
        recipe.addStep(step(recipe, 2, true, "Tablet weight", "mg", new BigDecimal("495"), new BigDecimal("505")));
        recipe.addStep(step(recipe, 3, false, null, null, null, null));
        if (approved) {
            recipe.approve(userId, Instant.now());
        }
        return recipe;
    }

    private MasterStep step(
            MasterRecipe recipe,
            int number,
            boolean requiresMeasurement,
            String parameter,
            String unit,
            BigDecimal lower,
            BigDecimal upper
    ) {
        return new MasterStep(UUID.randomUUID(), recipe, number, "Step " + number, requiresMeasurement,
                parameter, unit, lower, upper, userId, Instant.now());
    }

    private Batch batchFor(MasterRecipe recipe) {
        Batch batch = new Batch(UUID.randomUUID(), "LOT-001", recipe, BatchStatus.IN_PROGRESS, userId, Instant.now());
        recipe.getSteps().forEach(step ->
                batch.addStepRecord(new BatchStepRecord(UUID.randomUUID(), batch, step)));
        when(batchRepository.findWithStepsById(batch.getId())).thenReturn(Optional.of(batch));
        return batch;
    }

    private Measurement originalMeasurement(Batch batch, String value) {
        BatchStepRecord stepTwo = batch.getStepRecords().get(1);
        Measurement original = new Measurement(
                UUID.randomUUID(), stepTwo, new BigDecimal(value), "mg",
                MeasurementResult.OUT_OF_LIMITS, null, null, userId, Instant.now());
        when(measurementRepository.findById(original.getId())).thenReturn(Optional.of(original));
        return original;
    }
}