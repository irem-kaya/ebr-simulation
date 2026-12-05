package com.ebr.simulation.signature.repository;

import com.ebr.simulation.signature.entity.SignableType;
import com.ebr.simulation.signature.entity.Signature;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SignatureRepository extends JpaRepository<Signature, UUID> {

    List<Signature> findByEntityTypeAndEntityIdOrderBySignedAtAsc(SignableType entityType, UUID entityId);
}