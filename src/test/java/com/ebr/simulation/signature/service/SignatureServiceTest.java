package com.ebr.simulation.signature.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
class SignatureServiceTest {

    private static final String PASSWORD = "secret";
    private static final String HASH = "hash-v1";

    @Mock
    private SignatureRepository signatureRepository;
    @Mock
    private BatchRepository batchRepository;
    @Mock
    private DeviationRepository deviationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private SignatureHasher hasher;
    @Mock
    private AuditService auditService;

    private SignatureService service;
    private final UUID batchId = UUID.randomUUID();
    private Batch batch;

    @BeforeEach
    void setUp() {
        service = new SignatureService(signatureRepository, batchRepository, deviationRepository,
                userRepository, passwordEncoder, hasher, auditService, new ServerClock());
        batch = new Batch(batchId, "LOT-001", null, BatchStatus.PENDING_REVIEW, UUID.randomUUID(), Instant.now());
        when(batchRepository.findWithStepsById(batchId)).thenReturn(Optional.of(batch));
        when(batchRepository.existsById(batchId)).thenReturn(true);
        when(hasher.hashBatch(batch)).thenReturn(HASH);
        when(passwordEncoder.matches(eq(PASSWORD), any())).thenReturn(true);
        when(signatureRepository.saveAndFlush(any(Signature.class))).thenAnswer(inv -> inv.getArgument(0));
        existingBatchSignatures(List.of());
    }

    // ---------- happy path ----------

    @Test
    void operatorCanSignPreparedAndItIsAudited() {
        User operator = user("operator1", RoleName.OPERATOR);

        SignatureResponse response = service.signBatch(batchId, request(SignatureMeaning.PREPARED), as(operator));

        assertEquals(SignatureMeaning.PREPARED, response.meaning());
        assertEquals(HASH, response.contentHash());
        assertEquals("operator1", response.signerUsername());
        verify(signatureRepository).saveAndFlush(any(Signature.class));
        verify(auditService).record(eq(operator.getId()), eq("RECORD_SIGNED"), eq("BATCH"), eq(batchId),
                any(), eq("PREPARED"), any());
    }

    @Test
    void fullChainPreparedReviewedApprovedIsAccepted() {
        User operator = user("operator1", RoleName.OPERATOR);
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);
        User qa = user("qa1", RoleName.QA);
        Signature prepared = existing(SignatureMeaning.PREPARED, operator, HASH);
        Signature reviewed = existing(SignatureMeaning.REVIEWED, supervisor, HASH);
        existingBatchSignatures(List.of(prepared, reviewed));

        SignatureResponse response = service.signBatch(batchId, request(SignatureMeaning.APPROVED), as(qa));

        assertEquals(SignatureMeaning.APPROVED, response.meaning());
    }

    // ---------- re-authentication and role ----------

    @Test
    void wrongPasswordIsForbiddenAndNothingIsSaved() {
        User operator = user("operator1", RoleName.OPERATOR);
        when(passwordEncoder.matches(eq("wrong"), any())).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class, () -> service.signBatch(
                batchId, new SignRequest(SignatureMeaning.PREPARED, "wrong", null), as(operator)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(signatureRepository, never()).saveAndFlush(any(Signature.class));
    }

    @Test
    void operatorCannotSignAsApproved() {
        User operator = user("operator1", RoleName.OPERATOR);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.APPROVED), as(operator)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(signatureRepository, never()).saveAndFlush(any(Signature.class));
    }

    @Test
    void qaCannotSignAsPrepared() {
        User qa = user("qa1", RoleName.QA);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.PREPARED), as(qa)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void missingMeaningIsABadRequest() {
        User operator = user("operator1", RoleName.OPERATOR);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, new SignRequest(null, PASSWORD, null), as(operator)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    // ---------- sequence ----------

    @Test
    void reviewedRequiresPreparedFirst() {
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.REVIEWED), as(supervisor)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(signatureRepository, never()).saveAndFlush(any(Signature.class));
    }

    @Test
    void approvedRequiresReviewedFirst() {
        User operator = user("operator1", RoleName.OPERATOR);
        User qa = user("qa1", RoleName.QA);
        existingBatchSignatures(List.of(existing(SignatureMeaning.PREPARED, operator, HASH)));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.APPROVED), as(qa)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    // ---------- segregation of duties ----------

    @Test
    void sameUserCannotSignTheSameRecordTwice() {
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);
        existingBatchSignatures(List.of(existing(SignatureMeaning.PREPARED, supervisor, HASH)));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.REVIEWED), as(supervisor)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertTrue(ex.getMessage().contains("Segregation"));
        verify(signatureRepository, never()).saveAndFlush(any(Signature.class));
    }

    @Test
    void sameMeaningCannotBeSignedTwice() {
        User operator1 = user("operator1", RoleName.OPERATOR);
        User operator2 = user("operator2", RoleName.OPERATOR);
        existingBatchSignatures(List.of(existing(SignatureMeaning.PREPARED, operator1, HASH)));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.PREPARED), as(operator2)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    // ---------- signature chain ----------

    @Test
    void signatureIsRejectedWhenTheRecordChangedAfterAnEarlierSignature() {
        User operator = user("operator1", RoleName.OPERATOR);
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);
        existingBatchSignatures(List.of(existing(SignatureMeaning.PREPARED, operator, "hash-old")));
        when(hasher.hashBatch(batch)).thenReturn("hash-new");

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.REVIEWED), as(supervisor)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(signatureRepository, never()).saveAndFlush(any(Signature.class));
    }

    // ---------- when a record can be signed ----------

    @Test
    void batchThatIsNotPendingReviewCannotBeSigned() {
        User operator = user("operator1", RoleName.OPERATOR);
        batch.changeStatus(BatchStatus.IN_PROGRESS);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.signBatch(batchId, request(SignatureMeaning.PREPARED), as(operator)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void openDeviationCannotBeSigned() {
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);
        Deviation deviation = deviation(false);

        ApiException ex = assertThrows(ApiException.class, () -> service.signDeviation(
                batchId, deviation.getId(), request(SignatureMeaning.PREPARED), as(supervisor)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(signatureRepository, never()).saveAndFlush(any(Signature.class));
    }

    @Test
    void closedDeviationCanBeSigned() {
        User supervisor = user("supervisor1", RoleName.SUPERVISOR);
        Deviation deviation = deviation(true);

        SignatureResponse response = service.signDeviation(
                batchId, deviation.getId(), request(SignatureMeaning.PREPARED), as(supervisor));

        assertEquals(SignableType.DEVIATION, response.entityType());
        assertEquals(deviation.getId(), response.entityId());
    }

    // ---------- verification ----------

    @Test
    void verifyReportsIntactWhenHashesMatch() {
        User operator = user("operator1", RoleName.OPERATOR);
        existingBatchSignatures(List.of(existing(SignatureMeaning.PREPARED, operator, HASH)));

        SignatureVerificationResponse result = service.verifyBatch(batchId);

        assertTrue(result.intact());
        assertTrue(result.signatures().get(0).hashMatches());
    }

    @Test
    void verifyDetectsARecordChangedAfterSigning() {
        User operator = user("operator1", RoleName.OPERATOR);
        existingBatchSignatures(List.of(existing(SignatureMeaning.PREPARED, operator, "hash-old")));

        SignatureVerificationResponse result = service.verifyBatch(batchId);

        assertFalse(result.intact());
        assertFalse(result.signatures().get(0).hashMatches());
        assertEquals(HASH, result.currentHash());
    }

    // ---------- fixtures ----------

    private User user(String username, RoleName... roles) {
        User user = new User(UUID.randomUUID(), username, "encoded", "Full " + username, true, null, Instant.now());
        for (RoleName role : roles) {
            user.addRole(new Role(role));
        }
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    private CurrentUser as(User user) {
        return new CurrentUser(user.getId(), user.getUsername());
    }

    private SignRequest request(SignatureMeaning meaning) {
        return new SignRequest(meaning, PASSWORD, null);
    }

    private Signature existing(SignatureMeaning meaning, User signer, String hash) {
        return new Signature(UUID.randomUUID(), SignableType.BATCH, batchId, meaning, signer.getId(),
                signer.getUsername(), signer.getFullName(), Instant.now(), hash, null);
    }

    private void existingBatchSignatures(List<Signature> signatures) {
        when(signatureRepository.findByEntityTypeAndEntityIdOrderBySignedAtAsc(SignableType.BATCH, batchId))
                .thenReturn(signatures);
    }

    private Deviation deviation(boolean closed) {
        UUID userId = UUID.randomUUID();
        Deviation deviation = new Deviation(UUID.randomUUID(), batchId, 2, UUID.randomUUID(), userId, Instant.now());
        if (closed) {
            deviation.close(userId, Instant.now(), "Investigated and closed");
        }
        when(deviationRepository.findByIdAndBatchId(deviation.getId(), batchId)).thenReturn(Optional.of(deviation));
        when(hasher.hashDeviation(deviation)).thenReturn(HASH);
        return deviation;
    }
}