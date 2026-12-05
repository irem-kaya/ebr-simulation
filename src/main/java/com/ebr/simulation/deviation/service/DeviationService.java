package com.ebr.simulation.deviation.service;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.batch.entity.Batch;
import com.ebr.simulation.batch.entity.BatchStatus;
import com.ebr.simulation.batch.repository.BatchRepository;
import com.ebr.simulation.common.exception.ApiException;
import com.ebr.simulation.common.security.CurrentUser;
import com.ebr.simulation.common.time.ServerClock;
import com.ebr.simulation.deviation.dto.CloseDeviationRequest;
import com.ebr.simulation.deviation.dto.DeviationResponse;
import com.ebr.simulation.deviation.entity.Deviation;
import com.ebr.simulation.deviation.entity.DeviationStatus;
import com.ebr.simulation.deviation.repository.DeviationRepository;
import com.ebr.simulation.measurement.entity.Measurement;
import com.ebr.simulation.measurement.entity.MeasurementResult;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviationService {

    private static final int MAX_COMMENT_LENGTH = 500;

    private final DeviationRepository deviationRepository;
    private final BatchRepository batchRepository;
    private final AuditService auditService;
    private final ServerClock serverClock;

    public DeviationService(
            DeviationRepository deviationRepository,
            BatchRepository batchRepository,
            AuditService auditService,
            ServerClock serverClock
    ) {
        this.deviationRepository = deviationRepository;
        this.batchRepository = batchRepository;
        this.auditService = auditService;
        this.serverClock = serverClock;
    }

    /**
     * Called by BatchService inside its transaction, right after a measurement is saved.
     * The measurement and its deviation are committed together or not at all.
     */
    @Transactional
    public void openIfOutOfLimits(UUID batchId, int stepNumber, Measurement measurement, CurrentUser actor) {
        if (measurement.getResult() != MeasurementResult.OUT_OF_LIMITS) {
            return;
        }
        Deviation deviation = new Deviation(
                UUID.randomUUID(), batchId, stepNumber, measurement.getId(), actor.id(), serverClock.now());
        deviationRepository.save(deviation);
        auditService.record(
                actor.id(),
                "DEVIATION_OPENED",
                "DEVIATION",
                deviation.getId(),
                null,
                DeviationStatus.OPEN.name(),
                "Out-of-limits measurement at step " + stepNumber
        );
    }

    @Transactional
    public DeviationResponse close(UUID batchId, UUID deviationId, CloseDeviationRequest request, CurrentUser actor) {
        String comment = request == null || request.comment() == null ? "" : request.comment().trim();
        if (comment.isEmpty() || comment.length() > MAX_COMMENT_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A closure comment is required (max 500 characters)");
        }
        Batch batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Batch not found"));
        if (batch.getStatus() == BatchStatus.RELEASED || batch.getStatus() == BatchStatus.REJECTED) {
            throw new ApiException(HttpStatus.CONFLICT, "Deviations of a closed batch cannot be modified");
        }
        Deviation deviation = deviationRepository.findByIdAndBatchId(deviationId, batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Deviation not found"));
        if (!deviation.isOpen()) {
            throw new ApiException(HttpStatus.CONFLICT, "Deviation is already closed");
        }
        deviation.close(actor.id(), serverClock.now(), comment);
        deviationRepository.save(deviation);
        auditService.record(
                actor.id(),
                "DEVIATION_CLOSED",
                "DEVIATION",
                deviation.getId(),
                DeviationStatus.OPEN.name(),
                DeviationStatus.CLOSED.name(),
                comment
        );
        return DeviationResponse.from(deviation);
    }

    @Transactional(readOnly = true)
    public List<DeviationResponse> listForBatch(UUID batchId) {
        if (!batchRepository.existsById(batchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Batch not found");
        }
        return deviationRepository.findAllByBatchIdOrderByOpenedAtAsc(batchId).stream()
                .map(DeviationResponse::from)
                .toList();
    }
}