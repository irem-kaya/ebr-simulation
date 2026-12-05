package com.ebr.simulation.batch.repository;

import com.ebr.simulation.batch.entity.Batch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BatchRepository extends JpaRepository<Batch, UUID> {

    @EntityGraph(attributePaths = {"recipe", "stepRecords", "stepRecords.masterStep"})
    Optional<Batch> findWithStepsById(UUID id);

    @EntityGraph(attributePaths = "recipe")
    List<Batch> findAllByOrderByCreatedAtDesc();

    boolean existsByLotNumber(String lotNumber);
}