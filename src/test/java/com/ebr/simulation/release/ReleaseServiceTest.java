package com.ebr.simulation.release;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.auth.entity.Role;
import com.ebr.simulation.auth.entity.RoleName;
import com.ebr.simulation.auth.entity.User;
import com.ebr.simulation.auth.repository.UserRepository;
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
import com.ebr.simulation.release.service.ReleaseService;
import com.ebr.simulation.signature.entity.SignableType;
import com.ebr.simulation.signature.entity.Signature;
import com.ebr.simulation.signature.entity.SignatureMeaning;
import com.ebr.simulation.signature.repository.SignatureRepository;
import com.ebr.simulation.signature.service.SignatureHasher;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReleaseServiceTest {

    private static final String PASSWORD = "secret";
    private static final String HASH = "hash-v1";

    @Mock private BatchRepository batchRepository;
    @Mock private SignatureRepository signatureRepository;
    @Mock private DeviationRepository deviationRepository;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private SignatureHasher hasher;
    @Mock private MeasurementRepository measurementRepository;
    @Mock private BatchMapper batchMapper;
    @Mock private AuditService auditService;

    private ReleaseService service;
    private final UUID batchId = UUID.randomUUID();
    private Batch batch;
    private User qa;

    @BeforeEach
    void setUp() {
        service = new ReleaseService(batchRepository, signatureRepository, deviationRepository, userRepository,
                passwordEncoder, hasher, measurementRepository, batchMapper, auditService);
        batch = new Batch(batchId, "LOT-001", null, BatchStatus.PENDING_REVIEW, UUID.randomUUID(), Instant.now());
        when(batchRepository.findWithStepsById(batchId)).thenReturn(Optional.of(batch));
        when(hasher.hashBatch(batch)).thenReturn(HASH);
        when(passwordEncoder.matches(eq(PASSWORD), any())).thenReturn(true);
        when(deviationRepository.existsByBatchIdAndStatus(batchId, DeviationStatus.OPEN)).thenReturn(false);
        qa = user("qa1", RoleName.QA);
        signatures(SignatureMeaning.PREPARED, SignatureMeaning.REVIEWED, SignatureMeaning.APPROVED);
    }

    @Test
    void fullySignedBatchWithoutOpenDeviationsIsReleasedAndAudited() {
        service.release(batchId, decision(null), as(qa));

        assertEquals(BatchStatus.RELEASED, batch.getStatus());
        verify(auditService).record(eq(qa.getId()), eq("BATCH_RELEASED"), eq("BATCH"), eq(batchId),
                eq("PENDING_REVIEW"), eq("RELEASED"), any());
    }

    @Test
    void releaseWithoutApprovedSignatureIsRejected() {
        signatures(SignatureMeaning.PREPARED, SignatureMeaning.REVIEWED);

        assertConflictAndUnchanged(() -> service.release(batchId, decision(null), as(qa)));
    }

    @Test
    void releaseWithBrokenSignatureChainIsRejected() {
        when(hasher.hashBatch(batch)).thenReturn("hash-new");

        assertConflictAndUnchanged(() -> service.release(batchId, decision(null), as(qa)));
    }

    @Test
    void releaseWithOpenDeviationIsRejected() {
        when(deviationRepository.existsByBatchIdAndStatus(batchId, DeviationStatus.OPEN)).thenReturn(true);

        assertConflictAndUnchanged(() -> service.release(batchId, decision(null), as(qa)));
    }

    @Test
    void batchThatIsNotPendingReviewCannotBeReleased() {
        batch.changeStatus(BatchStatus.IN_PROGRESS);

        assertConflictAndUnchanged(() -> service.release(batchId, decision(null), as(qa)));
    }

    @Test
    void wrongPasswordIsForbidden() {
        when(passwordEncoder.matches(eq("wrong"), any())).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.release(batchId, new DecisionRequest("wrong", null), as(qa)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals(BatchStatus.PENDING_REVIEW, batch.getStatus());
    }

    @Test
    void nonQaUserCannotRelease() {
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.release(batchId, decision(null), as(supervisor)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals(BatchStatus.PENDING_REVIEW, batch.getStatus());
    }

    @Test
    void rejectNeedsAReason() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.reject(batchId, decision("  "), as(qa)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals(BatchStatus.PENDING_REVIEW, batch.getStatus());
    }

    @Test
    void qaCanRejectAPendingBatchWithAReasonAndItIsAudited() {
        service.reject(batchId, decision("Tablet weight trend unacceptable"), as(qa));

        assertEquals(BatchStatus.REJECTED, batch.getStatus());
        verify(auditService).record(eq(qa.getId()), eq("BATCH_REJECTED"), eq("BATCH"), eq(batchId),
                eq("PENDING_REVIEW"), eq("REJECTED"), eq("Tablet weight trend unacceptable"));
    }

    @Test
    void rejectWithWrongPasswordIsForbiddenAndBatchIsUnchanged() {
        when(passwordEncoder.matches(eq("wrong"), any())).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.reject(batchId, new DecisionRequest("wrong", "Tablet weight trend unacceptable"), as(qa)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals(BatchStatus.PENDING_REVIEW, batch.getStatus());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void nonQaUserCannotReject() {
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.reject(batchId, decision("Not allowed"), as(supervisor)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals(BatchStatus.PENDING_REVIEW, batch.getStatus());
    }

    @Test
    void releasedBatchCannotBeRejected() {
        batch.changeStatus(BatchStatus.RELEASED);

        assertConflictAndUnchanged(() -> service.reject(batchId, decision("Too late"), as(qa)));
    }

    // ---------- fixtures ----------

    private void assertConflictAndUnchanged(org.junit.jupiter.api.function.Executable action) {
        BatchStatus before = batch.getStatus();
        ApiException ex = assertThrows(ApiException.class, action);
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals(before, batch.getStatus());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any(), any());
    }

    private DecisionRequest decision(String reason) {
        return new DecisionRequest(PASSWORD, reason);
    }

    private User user(String username, RoleName role) {
        User user = new User(UUID.randomUUID(), username, "encoded", "Full " + username, true, null, Instant.now());
        user.addRole(new Role(role));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    private CurrentUser as(User user) {
        return new CurrentUser(user.getId(), user.getUsername());
    }

    private void signatures(SignatureMeaning... meanings) {
        List<Signature> list = java.util.Arrays.stream(meanings)
                .map(m -> new Signature(UUID.randomUUID(), SignableType.BATCH, batchId, m, UUID.randomUUID(),
                        "u-" + m, "User " + m, Instant.now(), HASH, null))
                .toList();
        when(signatureRepository.findByEntityTypeAndEntityIdOrderBySignedAtAsc(SignableType.BATCH, batchId))
                .thenReturn(list);
    }
}