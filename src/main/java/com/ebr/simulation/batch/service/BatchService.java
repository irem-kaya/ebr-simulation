package com.ebr.simulation.batch.service;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.batch.dto.BatchResponse;
import com.ebr.simulation.batch.dto.BatchSummaryResponse;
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
import com.ebr.simulation.measurement.service.LimitEvaluator;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.MasterStep;
import com.ebr.simulation.recipe.repository.MasterRecipeRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BatchService {

    private static final int MAX_LOT_LENGTH = 60;
    private static final int MAX_REASON_LENGTH = 500;

    private final BatchRepository batchRepository;
    private final MeasurementRepository measurementRepository;
    private final MasterRecipeRepository recipeRepository;
    private final AuditService auditService;
    private final ServerClock serverClock;
    private final BatchMapper batchMapper;
    private final DeviationService deviationService;

    public BatchService(
            BatchRepository batchRepository,
            MeasurementRepository measurementRepository,
            MasterRecipeRepository recipeRepository,
            AuditService auditService,
            ServerClock serverClock,
            BatchMapper batchMapper,
            DeviationService deviationService
    ) {
        this.batchRepository = batchRepository;
        this.measurementRepository = measurementRepository;
        this.recipeRepository = recipeRepository;
        this.auditService = auditService;
        this.serverClock = serverClock;
        this.batchMapper = batchMapper;
        this.deviationService = deviationService;
    }

    @Transactional
    public BatchResponse create(CreateBatchRequest request, CurrentUser actor) {
        if (request == null || request.recipeId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "recipeId is required");
        }
        String lotNumber = request.lotNumber() == null ? "" : request.lotNumber().trim();
        if (lotNumber.isEmpty() || lotNumber.length() > MAX_LOT_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "lotNumber is required (max 60 characters)");
        }
        MasterRecipe recipe = recipeRepository.findWithStepsById(request.recipeId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recipe not found"));
        if (!recipe.isApproved()) {
            throw new ApiException(HttpStatus.CONFLICT, "Batches can only be created from an APPROVED recipe");
        }
        if (recipe.getSteps().isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "The recipe has no steps");
        }
        if (batchRepository.existsByLotNumber(lotNumber)) {
            throw new ApiException(HttpStatus.CONFLICT, "Lot number already exists");
        }

        Instant now = serverClock.now();
        Batch batch = new Batch(UUID.randomUUID(), lotNumber, recipe, BatchStatus.IN_PROGRESS, actor.id(), now);
        recipe.getSteps().forEach(step ->
                batch.addStepRecord(new BatchStepRecord(UUID.randomUUID(), batch, step)));
        Batch saved = batchRepository.save(batch);

        auditService.record(
                actor.id(),
                "BATCH_CREATED",
                "BATCH",
                saved.getId(),
                null,
                lotNumber + " (" + recipe.getProductName() + " v" + recipe.getVersion() + ")",
                "Batch created from approved recipe"
        );
        return batchMapper.toResponse(saved, List.of());
    }

    @Transactional
    public BatchResponse completeStep(UUID batchId, int stepNumber, CompleteStepRequest request, CurrentUser actor) {
        Batch batch = getBatch(batchId);
        if (batch.getStatus() != BatchStatus.IN_PROGRESS) {
            throw new ApiException(HttpStatus.CONFLICT, "Steps can only be executed while the batch is IN_PROGRESS");
        }
        BatchStepRecord record = findStepRecord(batch, stepNumber);
        if (record.isCompleted()) {
            throw new ApiException(HttpStatus.CONFLICT, "Step " + stepNumber + " is already completed");
        }
        boolean previousStepOpen = batch.getStepRecords().stream()
                .anyMatch(other -> other.getStepNumber() < stepNumber && !other.isCompleted());
        if (previousStepOpen) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Step " + stepNumber + " cannot be executed before the previous steps are completed");
        }

        MasterStep masterStep = record.getMasterStep();
        BigDecimal value = request == null ? null : request.measuredValue();
        Instant now = serverClock.now();
        Measurement measurement = null;
        if (masterStep.isRequiresMeasurement()) {
            if (value == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Step " + stepNumber + " requires a measurement");
            }
            measurement = newMeasurement(record, masterStep, value, null, null, actor, now);
            measurementRepository.save(measurement);
            deviationService.openIfOutOfLimits(batch.getId(), stepNumber, measurement, actor);
        } else if (value != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Step " + stepNumber + " does not accept a measurement");
        }

        record.complete(actor.id(), now);
        auditService.record(
                actor.id(),
                "STEP_COMPLETED",
                "BATCH_STEP",
                record.getId(),
                "PENDING",
                "COMPLETED",
                "Lot " + batch.getLotNumber() + ", step " + stepNumber
        );
        if (measurement != null) {
            auditService.record(
                    actor.id(),
                    "MEASUREMENT_RECORDED",
                    "MEASUREMENT",
                    measurement.getId(),
                    null,
                    describe(measurement),
                    "Lot " + batch.getLotNumber() + ", step " + stepNumber
            );
        }
        if (batch.allStepsCompleted()) {
            batch.changeStatus(BatchStatus.PENDING_REVIEW);
            auditService.record(
                    actor.id(),
                    "BATCH_STATUS_CHANGED",
                    "BATCH",
                    batch.getId(),
                    BatchStatus.IN_PROGRESS.name(),
                    BatchStatus.PENDING_REVIEW.name(),
                    "All steps completed"
            );
        }
        return respond(batch);
    }

    @Transactional
    public BatchResponse correctMeasurement(
            UUID batchId,
            int stepNumber,
            UUID measurementId,
            CorrectMeasurementRequest request,
            CurrentUser actor
    ) {
        if (request == null || request.measuredValue() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "measuredValue is required");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty() || reason.length() > MAX_REASON_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A correction reason is required (max 500 characters)");
        }
        Batch batch = getBatch(batchId);
        if (batch.getStatus() == BatchStatus.RELEASED || batch.getStatus() == BatchStatus.REJECTED) {
            throw new ApiException(HttpStatus.CONFLICT, "Measurements of a closed batch cannot be corrected");
        }
        BatchStepRecord record = findStepRecord(batch, stepNumber);
        Measurement original = measurementRepository.findById(measurementId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Measurement not found"));
        if (!original.getStepRecord().getId().equals(record.getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Measurement does not belong to this step");
        }
        if (measurementRepository.existsByCorrectsMeasurementId(original.getId())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This measurement has already been corrected. Correct the latest measurement instead");
        }

        Measurement correction = newMeasurement(
                record, record.getMasterStep(), request.measuredValue(), original.getId(), reason, actor, serverClock.now());
        measurementRepository.save(correction);
        deviationService.openIfOutOfLimits(batch.getId(), stepNumber, correction, actor);

        auditService.record(
                actor.id(),
                "MEASUREMENT_CORRECTED",
                "MEASUREMENT",
                correction.getId(),
                describe(original),
                describe(correction),
                reason
        );
        return respond(batch);
    }

    @Transactional(readOnly = true)
    public BatchResponse getById(UUID batchId) {
        return respond(getBatch(batchId));
    }

    @Transactional(readOnly = true)
    public List<BatchSummaryResponse> list() {
        return batchRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(batchMapper::toSummary)
                .toList();
    }

    private Measurement newMeasurement(
            BatchStepRecord record,
            MasterStep masterStep,
            BigDecimal value,
            UUID correctsMeasurementId,
            String correctionReason,
            CurrentUser actor,
            Instant now
    ) {
        MeasurementResult result = LimitEvaluator.evaluate(value, masterStep.getLowerLimit(), masterStep.getUpperLimit());
        return new Measurement(
                UUID.randomUUID(),
                record,
                value,
                masterStep.getUnit(),
                result,
                correctsMeasurementId,
                correctionReason,
                actor.id(),
                now
        );
    }

    private String describe(Measurement measurement) {
        return measurement.getMeasuredValue().stripTrailingZeros().toPlainString()
                + " " + measurement.getUnit() + " (" + measurement.getResult() + ")";
    }

    private Batch getBatch(UUID batchId) {
        return batchRepository.findWithStepsById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Batch not found"));
    }

    private BatchStepRecord findStepRecord(Batch batch, int stepNumber) {
        return batch.getStepRecords().stream()
                .filter(record -> record.getStepNumber() == stepNumber)
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Step " + stepNumber + " not found"));
    }

    private BatchResponse respond(Batch batch) {
        return batchMapper.toResponse(batch, measurementRepository.findAllByBatchId(batch.getId()));
    }
}