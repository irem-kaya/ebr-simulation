package com.ebr.simulation.batch.service;

import com.ebr.simulation.batch.dto.BatchResponse;
import com.ebr.simulation.batch.dto.BatchSummaryResponse;
import com.ebr.simulation.batch.dto.MeasurementResponse;
import com.ebr.simulation.batch.dto.StepRecordResponse;
import com.ebr.simulation.batch.entity.Batch;
import com.ebr.simulation.batch.entity.BatchStepRecord;
import com.ebr.simulation.measurement.entity.Measurement;
import com.ebr.simulation.recipe.entity.MasterRecipe;
import com.ebr.simulation.recipe.entity.MasterStep;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class BatchMapper {

    public BatchResponse toResponse(Batch batch, List<Measurement> measurements) {
        Map<UUID, List<MeasurementResponse>> byStepRecord = new HashMap<>();
        for (Measurement measurement : measurements) {
            byStepRecord
                    .computeIfAbsent(measurement.getStepRecord().getId(), key -> new ArrayList<>())
                    .add(toMeasurementResponse(measurement));
        }
        List<StepRecordResponse> steps = batch.getStepRecords().stream()
                .map(record -> toStepResponse(record, byStepRecord.getOrDefault(record.getId(), List.of())))
                .toList();
        MasterRecipe recipe = batch.getRecipe();
        return new BatchResponse(
                batch.getId(),
                batch.getLotNumber(),
                recipe.getId(),
                recipe.getProductName(),
                recipe.getVersion(),
                batch.getStatus(),
                batch.getCreatedBy(),
                batch.getCreatedAt(),
                steps
        );
    }

    public BatchSummaryResponse toSummary(Batch batch) {
        MasterRecipe recipe = batch.getRecipe();
        return new BatchSummaryResponse(
                batch.getId(),
                batch.getLotNumber(),
                recipe.getProductName(),
                recipe.getVersion(),
                batch.getStatus(),
                batch.getCreatedAt()
        );
    }

    private StepRecordResponse toStepResponse(BatchStepRecord record, List<MeasurementResponse> measurements) {
        MasterStep step = record.getMasterStep();
        return new StepRecordResponse(
                record.getStepNumber(),
                step.getInstruction(),
                step.isRequiresMeasurement(),
                step.getParameterName(),
                step.getUnit(),
                step.getLowerLimit(),
                step.getUpperLimit(),
                record.getStatus(),
                record.getCompletedBy(),
                record.getCompletedAt(),
                measurements
        );
    }

    private MeasurementResponse toMeasurementResponse(Measurement measurement) {
        return new MeasurementResponse(
                measurement.getId(),
                measurement.getMeasuredValue(),
                measurement.getUnit(),
                measurement.getResult(),
                measurement.getCorrectsMeasurementId(),
                measurement.getCorrectionReason(),
                measurement.getRecordedBy(),
                measurement.getRecordedAt()
        );
    }
}