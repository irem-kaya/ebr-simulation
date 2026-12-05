package com.ebr.simulation.deviation.repository;

import com.ebr.simulation.deviation.entity.Deviation;
import com.ebr.simulation.deviation.entity.DeviationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviationRepository extends JpaRepository<Deviation, UUID> {

    List<Deviation> findAllByBatchIdOrderByOpenedAtAsc(UUID batchId);

    Optional<Deviation> findByIdAndBatchId(UUID id, UUID batchId);

    /** Used by the Release phase: a batch with open deviations cannot be released. */
    boolean existsByBatchIdAndStatus(UUID batchId, DeviationStatus status);
}