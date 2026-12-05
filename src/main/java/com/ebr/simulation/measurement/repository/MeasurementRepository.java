package com.ebr.simulation.measurement.repository;

import com.ebr.simulation.measurement.entity.Measurement;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeasurementRepository extends JpaRepository<Measurement, UUID> {

    @Query("select m from Measurement m where m.stepRecord.batch.id = :batchId order by m.recordedAt asc")
    List<Measurement> findAllByBatchId(@Param("batchId") UUID batchId);

    boolean existsByCorrectsMeasurementId(UUID correctsMeasurementId);
}