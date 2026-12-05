package com.ebr.simulation.signature.service;

import com.ebr.simulation.batch.entity.Batch;
import com.ebr.simulation.batch.entity.BatchStepRecord;
import com.ebr.simulation.deviation.entity.Deviation;
import com.ebr.simulation.measurement.entity.Measurement;
import com.ebr.simulation.measurement.repository.MeasurementRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Deterministic SHA-256 of the record content that a signature covers.
 * Batch status is deliberately excluded: it changes after signing (PENDING_REVIEW -> RELEASED).
 * Must be called inside a transaction (it reads lazy associations).
 */
@Component
public class SignatureHasher {

    private final MeasurementRepository measurementRepository;

    public SignatureHasher(MeasurementRepository measurementRepository) {
        this.measurementRepository = measurementRepository;
    }

    public String hashBatch(Batch batch) {
        StringBuilder sb = new StringBuilder("BATCH\n");
        field(sb, batch.getId());
        field(sb, batch.getLotNumber());
        field(sb, batch.getRecipe().getId());
        sb.append('\n');
        List<BatchStepRecord> steps = batch.getStepRecords().stream()
                .sorted(Comparator.comparingInt(BatchStepRecord::getStepNumber))
                .toList();
        for (BatchStepRecord step : steps) {
            sb.append("STEP");
            field(sb, step.getStepNumber());
            field(sb, step.getStatus());
            field(sb, step.getCompletedBy());
            field(sb, step.getCompletedAt());
            sb.append('\n');
        }
        List<Measurement> measurements = measurementRepository.findAllByBatchId(batch.getId()).stream()
                .sorted(Comparator.comparing(Measurement::getRecordedAt).thenComparing(Measurement::getId))
                .toList();
        for (Measurement m : measurements) {
            sb.append("MEAS");
            field(sb, m.getId());
            field(sb, m.getStepRecord().getStepNumber());
            field(sb, m.getMeasuredValue());
            field(sb, m.getUnit());
            field(sb, m.getResult());
            field(sb, m.getCorrectsMeasurementId());
            field(sb, m.getCorrectionReason());
            field(sb, m.getRecordedBy());
            field(sb, m.getRecordedAt());
            sb.append('\n');
        }
        return sha256(sb.toString());
    }

    public String hashDeviation(Deviation d) {
        StringBuilder sb = new StringBuilder("DEVIATION\n");
        field(sb, d.getId());
        field(sb, d.getBatchId());
        field(sb, d.getStepNumber());
        field(sb, d.getMeasurementId());
        field(sb, d.getStatus());
        field(sb, d.getOpenedBy());
        field(sb, d.getOpenedAt());
        field(sb, d.getClosedBy());
        field(sb, d.getClosedAt());
        field(sb, d.getClosureComment());
        return sha256(sb.toString());
    }

    /** Length-prefixed fields, so no value can be confused with a separator. */
    private static void field(StringBuilder sb, Object value) {
        String text;
        if (value == null) {
            text = "";
        } else if (value instanceof BigDecimal number) {
            text = number.stripTrailingZeros().toPlainString();
        } else if (value instanceof Instant instant) {
            text = instant.truncatedTo(ChronoUnit.MICROS).toString();
        } else {
            text = value.toString();
        }
        sb.append('|').append(text.length()).append(':').append(text);
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}