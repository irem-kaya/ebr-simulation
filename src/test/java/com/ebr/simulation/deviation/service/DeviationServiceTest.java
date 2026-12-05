package com.ebr.simulation.deviation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
class DeviationServiceTest {

    @Mock
    private DeviationRepository deviationRepository;
    @Mock
    private BatchRepository batchRepository;
    @Mock
    private AuditService auditService;

    private DeviationService service;

    private final UUID batchId = UUID.randomUUID();
    private final UUID qaId = UUID.randomUUID();
    private final CurrentUser qa = new CurrentUser(qaId, "qa1");

    @BeforeEach
    void setUp() {
        service = new DeviationService(deviationRepository, batchRepository, auditService, new ServerClock());
        when(deviationRepository.save(any(Deviation.class))).thenAnswer(i -> i.getArgument(0));
    }

    private Measurement measurement(MeasurementResult result) {
        return new Measurement(UUID.randomUUID(), null, new BigDecimal("20"), "min", result,
                null, null, UUID.randomUUID(), Instant.now());
    }

    private Batch batchWithStatus(BatchStatus status) {
        Batch batch = mock(Batch.class);
        when(batch.getStatus()).thenReturn(status);
        when(batchRepository.findById(batchId)).thenReturn(Optional.of(batch));
        return batch;
    }

    private Deviation openDeviation() {
        Deviation d = new Deviation(UUID.randomUUID(), batchId, 2, UUID.randomUUID(), UUID.randomUUID(), Instant.now());
        when(deviationRepository.findByIdAndBatchId(d.getId(), batchId)).thenReturn(Optional.of(d));
        return d;
    }

    @Test
    void outOfLimitsMeasurementOpensDeviation() {
        Measurement m = measurement(MeasurementResult.OUT_OF_LIMITS);

        service.openIfOutOfLimits(batchId, 2, m, qa);

        ArgumentCaptor<Deviation> captor = ArgumentCaptor.forClass(Deviation.class);
        verify(deviationRepository).save(captor.capture());
        assertEquals(DeviationStatus.OPEN, captor.getValue().getStatus());
        assertEquals(m.getId(), captor.getValue().getMeasurementId());
        assertEquals(2, captor.getValue().getStepNumber());
        assertEquals(qaId, captor.getValue().getOpenedBy());
        verify(auditService).record(eq(qaId), eq("DEVIATION_OPENED"), eq("DEVIATION"),
                any(), any(), any(), any());
    }

    @Test
    void withinLimitsMeasurementDoesNotOpenDeviation() {
        service.openIfOutOfLimits(batchId, 2, measurement(MeasurementResult.WITHIN_LIMITS), qa);

        verify(deviationRepository, never()).save(any(Deviation.class));
    }

    @Test
    void closingRequiresComment() {
        batchWithStatus(BatchStatus.PENDING_REVIEW);
        Deviation d = openDeviation();

        ApiException ex = assertThrows(ApiException.class,
                () -> service.close(batchId, d.getId(), new CloseDeviationRequest("  "), qa));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals(DeviationStatus.OPEN, d.getStatus());
    }

    @Test
    void closeRecordsWhoWhenAndWhy() {
        batchWithStatus(BatchStatus.PENDING_REVIEW);
        Deviation d = openDeviation();

        DeviationResponse response = service.close(batchId, d.getId(), new CloseDeviationRequest("Investigated, no impact"), qa);

        assertEquals(DeviationStatus.CLOSED, response.status());
        assertEquals(qaId, response.closedBy());
        assertEquals("Investigated, no impact", response.closureComment());
        verify(auditService).record(eq(qaId), eq("DEVIATION_CLOSED"), eq("DEVIATION"),
                eq(d.getId()), eq("OPEN"), eq("CLOSED"), eq("Investigated, no impact"));
    }

    @Test
    void closingTwiceIsRejected() {
        batchWithStatus(BatchStatus.PENDING_REVIEW);
        Deviation d = openDeviation();
        service.close(batchId, d.getId(), new CloseDeviationRequest("first"), qa);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.close(batchId, d.getId(), new CloseDeviationRequest("second"), qa));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void deviationOfReleasedBatchCannotBeClosed() {
        batchWithStatus(BatchStatus.RELEASED);
        Deviation d = openDeviation();

        ApiException ex = assertThrows(ApiException.class,
                () -> service.close(batchId, d.getId(), new CloseDeviationRequest("late"), qa));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void unknownDeviationIsNotFound() {
        batchWithStatus(BatchStatus.IN_PROGRESS);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.close(batchId, UUID.randomUUID(), new CloseDeviationRequest("x"), qa));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }
}