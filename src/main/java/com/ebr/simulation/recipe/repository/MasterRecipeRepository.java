package com.ebr.simulation.recipe.repository;

import com.ebr.simulation.recipe.entity.MasterRecipe;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MasterRecipeRepository extends JpaRepository<MasterRecipe, UUID> {

    boolean existsByProductNameAndVersion(String productName, int version);

    boolean existsByProductNameAndVersionAndIdNot(String productName, int version, UUID id);

    Optional<MasterRecipe> findByProductNameAndVersion(String productName, int version);

    @EntityGraph(attributePaths = "steps")
    @Query("select r from MasterRecipe r where r.id = :id")
    Optional<MasterRecipe> findWithStepsById(@Param("id") UUID id);

    @Override
    @EntityGraph(attributePaths = "steps")
    List<MasterRecipe> findAll();
}
