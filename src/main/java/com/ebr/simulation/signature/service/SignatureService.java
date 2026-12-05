package com.ebr.simulation.signature.service;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.auth.entity.RoleName;
import com.ebr.simulation.auth.entity.User;
import com.ebr.simulation.auth.repository.UserRepository;
import com.ebr.simulation.batch.entity.Batch;
import com.ebr.simulation.batch.entity.BatchStatus;
import com.ebr.simulation.batch.repository.BatchRepository;
import com.ebr.simulation.common.exception.ApiException;
import com.ebr.simulation.common.security.CurrentUser;
import com.ebr.simulation.common.time.ServerClock;
import com.ebr.simulation.deviation.entity.Deviation;
import com.ebr.simulation.deviation.repository.DeviationRepository;
import com.ebr.simulation.signature.dto.SignRequest;
import com.ebr.simulation.signature.dto.SignatureResponse;
import com.ebr.simulation.signature.dto.SignatureVerificationResponse;
import com.ebr.simulation.signature.entity.SignableType;
import com.ebr.simulation.signature.entity.Signature;
import com.ebr.simulation.signature.entity.SignatureMeaning;
import com.ebr.simulation.signature.repository.SignatureRepository;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignatureService {

    private static final int MAX_COMMENT_LENGTH = 500;

    private static final Map<SignatureMeaning, Set<RoleName>> ALLOWED_ROLES = Map.of(
            SignatureMeaning.PREPARED, EnumSet.of(RoleName.OPERATOR, RoleName.SUPERVISOR),
            SignatureMeaning.REVIEWED, EnumSet.of(RoleName.SUPERVISOR),
            SignatureMeaning.APPROVED, EnumSet.of(RoleName.QA)
    );

    private static final Map<SignatureMeaning, SignatureMeaning> PREREQUISITE = Map.of(
            SignatureMeaning.REVIEWED, SignatureMeaning.PREPARED,
            SignatureMeaning.APPROVED, SignatureMeaning.REVIEWED
    );

    private final SignatureRepository signatureRepository;
    private final BatchRepository batchRepository;
    private final DeviationRepository deviationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SignatureHasher hasher;
    private final AuditService auditService;
    private final ServerClock serverClock;

    public SignatureService(
            SignatureRepository signatureRepository,
            BatchRepository batchRepository,
            DeviationRepository deviationRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            SignatureHasher hasher,
            AuditService auditService,
            ServerClock serverClock
    ) {
        this.signatureRepository = signatureRepository;
        this.batchRepository = batchRepository;
        this.deviationRepository = deviationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.hasher = hasher;
        this.auditService = auditService;
        this.serverClock = serverClock;
    }

    @Transactional
    public SignatureResponse signBatch(UUID batchId, SignRequest request, CurrentUser actor) {
        validate(request);
        User user = reauthenticate(request, actor);
        requireRole(user, request.meaning());
        Batch batch = batchRepository.findWithStepsById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Batch not found"));
        if (batch.getStatus() != BatchStatus.PENDING_REVIEW) {
            throw new ApiException(HttpStatus.CONFLICT, "A batch can only be signed while it is PENDING_REVIEW");
        }
        String hash = hasher.hashBatch(batch);
        return sign(SignableType.BATCH, batchId, "Lot " + batch.getLotNumber(), hash, request, user);
    }

    @Transactional
    public SignatureResponse signDeviation(UUID batchId, UUID deviationId, SignRequest request, CurrentUser actor) {
        validate(request);
        User user = reauthenticate(request, actor);
        requireRole(user, request.meaning());
        Deviation deviation = findDeviation(batchId, deviationId);
        if (deviation.isOpen()) {
            throw new ApiException(HttpStatus.CONFLICT, "Only a CLOSED deviation can be signed");
        }
        String hash = hasher.hashDeviation(deviation);
        return sign(SignableType.DEVIATION, deviationId, "Deviation at step " + deviation.getStepNumber(),
                hash, request, user);
    }

    @Transactional(readOnly = true)
    public SignatureVerificationResponse verifyBatch(UUID batchId) {
        Batch batch = batchRepository.findWithStepsById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Batch not found"));
        return verify(SignableType.BATCH, batchId, hasher.hashBatch(batch));
    }

    @Transactional(readOnly = true)
    public SignatureVerificationResponse verifyDeviation(UUID batchId, UUID deviationId) {
        Deviation deviation = findDeviation(batchId, deviationId);
        return verify(SignableType.DEVIATION, deviationId, hasher.hashDeviation(deviation));
    }

    private SignatureResponse sign(
            SignableType type, UUID entityId, String label, String hash, SignRequest request, User user
    ) {
        SignatureMeaning meaning = request.meaning();
        List<Signature> existing = signatureRepository.findByEntityTypeAndEntityIdOrderBySignedAtAsc(type, entityId);
        if (existing.stream().anyMatch(s -> s.getMeaning() == meaning)) {
            throw new ApiException(HttpStatus.CONFLICT, "This record is already signed as " + meaning);
        }
        if (existing.stream().anyMatch(s -> s.getUserId().equals(user.getId()))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Segregation of duties: the same user cannot sign this record twice");
        }
        SignatureMeaning required = PREREQUISITE.get(meaning);
        if (required != null && existing.stream().noneMatch(s -> s.getMeaning() == required)) {
            throw new ApiException(HttpStatus.CONFLICT, meaning + " requires a " + required + " signature first");
        }
        if (existing.stream().anyMatch(s -> !s.getContentHash().equals(hash))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The record changed after an earlier signature; the signature chain is no longer valid");
        }

        String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().trim();
        Signature signature = new Signature(
                UUID.randomUUID(), type, entityId, meaning, user.getId(),
                user.getUsername(), user.getFullName(), serverClock.now(), hash, comment);
        try {
            signatureRepository.saveAndFlush(signature);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "This signature conflicts with an existing one");
        }
        auditService.record(
                user.getId(),
                "RECORD_SIGNED",
                type.name(),
                entityId,
                null,
                meaning.name(),
                label + ", signed by " + user.getUsername() + ", sha256 " + hash
        );
        return SignatureResponse.from(signature);
    }

    private SignatureVerificationResponse verify(SignableType type, UUID entityId, String currentHash) {
        List<SignatureVerificationResponse.Entry> entries = signatureRepository
                .findByEntityTypeAndEntityIdOrderBySignedAtAsc(type, entityId).stream()
                .map(s -> new SignatureVerificationResponse.Entry(
                        SignatureResponse.from(s), s.getContentHash().equals(currentHash)))
                .toList();
        boolean intact = entries.stream().allMatch(SignatureVerificationResponse.Entry::hashMatches);
        return new SignatureVerificationResponse(type, entityId, currentHash, intact, entries);
    }

    private Deviation findDeviation(UUID batchId, UUID deviationId) {
        if (!batchRepository.existsById(batchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Batch not found");
        }
        return deviationRepository.findByIdAndBatchId(deviationId, batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Deviation not found"));
    }

    private void validate(SignRequest request) {
        if (request == null || request.meaning() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "meaning is required");
        }
        if (request.password() == null || request.password().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "password is required to sign");
        }
        if (request.comment() != null && request.comment().trim().length() > MAX_COMMENT_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "comment is too long (max 500 characters)");
        }
    }

    private User reauthenticate(SignRequest request, CurrentUser actor) {
        User user = userRepository.findById(actor.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not authenticated"));
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Re-authentication failed");
        }
        return user;
    }

    private void requireRole(User user, SignatureMeaning meaning) {
        Set<RoleName> allowed = ALLOWED_ROLES.get(meaning);
        boolean permitted = user.getRoles().stream().anyMatch(role -> allowed.contains(role.getName()));
        if (!permitted) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your role is not allowed to sign as " + meaning);
        }
    }
}