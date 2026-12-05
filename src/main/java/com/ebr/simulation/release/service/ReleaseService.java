package com.ebr.simulation.release.service;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.auth.entity.RoleName;
import com.ebr.simulation.auth.entity.User;
import com.ebr.simulation.auth.repository.UserRepository;
import com.ebr.simulation.batch.dto.BatchResponse;
import com.ebr.simulation.batch.entity.Batch;
import com.ebr.simulation.batch.entity.BatchStatus;
import com.ebr.simulation.batch.repository.BatchRepository;
import com.ebr.simulation.batch.service.BatchMapper;
import com.ebr.simulation.common.exception.ApiException;
import com.ebr.simulation.common.security.CurrentUser;
import com.ebr.simulation.deviation.entity.DeviationStatus;
import com.ebr.simulation.deviation.repository.DeviationRepository;
import com.ebr.simulation.measurement.repository.MeasurementRepository;
import com.ebr.simulation.release.dto.DecisionRequest;
import com.ebr.simulation.signature.entity.SignableType;
import com.ebr.simulation.signature.entity.Signature;
import com.ebr.simulation.signature.entity.SignatureMeaning;
import com.ebr.simulation.signature.repository.SignatureRepository;
import com.ebr.simulation.signature.service.SignatureHasher;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReleaseService {

    private static final int MAX_REASON_LENGTH = 500;

    private final BatchRepository batchRepository;
    private final SignatureRepository signatureRepository;
    private final DeviationRepository deviationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SignatureHasher hasher;
    private final MeasurementRepository measurementRepository;
    private final BatchMapper batchMapper;
    private final AuditService auditService;

    public ReleaseService(
            BatchRepository batchRepository,
            SignatureRepository signatureRepository,
            DeviationRepository deviationRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            SignatureHasher hasher,
            MeasurementRepository measurementRepository,
            BatchMapper batchMapper,
            AuditService auditService
    ) {
        this.batchRepository = batchRepository;
        this.signatureRepository = signatureRepository;
        this.deviationRepository = deviationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.hasher = hasher;
        this.measurementRepository = measurementRepository;
        this.batchMapper = batchMapper;
        this.auditService = auditService;
    }

    @Transactional
    public BatchResponse release(UUID batchId, DecisionRequest request, CurrentUser actor) {
        User user = reauthenticateQa(request, actor);
        Batch batch = pendingBatch(batchId);

        List<Signature> signatures = signatureRepository
                .findByEntityTypeAndEntityIdOrderBySignedAtAsc(SignableType.BATCH, batchId);
        for (SignatureMeaning meaning : SignatureMeaning.values()) {
            if (signatures.stream().noneMatch(s -> s.getMeaning() == meaning)) {
                throw new ApiException(HttpStatus.CONFLICT, "The batch is missing the " + meaning + " signature");
            }
        }
        String hash = hasher.hashBatch(batch);
        if (signatures.stream().anyMatch(s -> !s.getContentHash().equals(hash))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The batch record changed after it was signed; the signature chain is no longer valid");
        }
        if (deviationRepository.existsByBatchIdAndStatus(batchId, DeviationStatus.OPEN)) {
            throw new ApiException(HttpStatus.CONFLICT, "A batch with open deviations cannot be released");
        }

        batch.changeStatus(BatchStatus.RELEASED);
        String note = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
        auditService.record(user.getId(), "BATCH_RELEASED", "BATCH", batchId,
                BatchStatus.PENDING_REVIEW.name(), BatchStatus.RELEASED.name(),
                note != null ? note : "Lot " + batch.getLotNumber() + " released");
        return respond(batch);
    }

    @Transactional
    public BatchResponse reject(UUID batchId, DecisionRequest request, CurrentUser actor) {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty() || reason.length() > MAX_REASON_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A rejection reason is required (max 500 characters)");
        }
        User user = reauthenticateQa(request, actor);
        Batch batch = pendingBatch(batchId);

        batch.changeStatus(BatchStatus.REJECTED);
        auditService.record(user.getId(), "BATCH_REJECTED", "BATCH", batchId,
                BatchStatus.PENDING_REVIEW.name(), BatchStatus.REJECTED.name(), reason);
        return respond(batch);
    }

    private Batch pendingBatch(UUID batchId) {
        Batch batch = batchRepository.findWithStepsById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Batch not found"));
        if (batch.getStatus() != BatchStatus.PENDING_REVIEW) {
            throw new ApiException(HttpStatus.CONFLICT, "Only a PENDING_REVIEW batch can be released or rejected");
        }
        return batch;
    }

    private User reauthenticateQa(DecisionRequest request, CurrentUser actor) {
        if (request == null || request.password() == null || request.password().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "password is required");
        }
        User user = userRepository.findById(actor.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not authenticated"));
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Re-authentication failed");
        }
        if (user.getRoles().stream().noneMatch(r -> r.getName() == RoleName.QA)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only QA can release or reject a batch");
        }
        return user;
    }

    private BatchResponse respond(Batch batch) {
        return batchMapper.toResponse(batch, measurementRepository.findAllByBatchId(batch.getId()));
    }
}