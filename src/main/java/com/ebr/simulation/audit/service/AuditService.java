package com.ebr.simulation.audit.service;

import com.ebr.simulation.audit.entity.AuditLog;
import com.ebr.simulation.audit.repository.AuditLogRepository;
import com.ebr.simulation.common.time.ServerClock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final ServerClock serverClock;

    public AuditService(AuditLogRepository auditLogRepository, ServerClock serverClock) {
        this.auditLogRepository = auditLogRepository;
        this.serverClock = serverClock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            UUID userId,
            String action,
            String entityType,
            UUID entityId,
            String oldValue,
            String newValue,
            String reason
    ) {
        AuditLog entry = new AuditLog(
                UUID.randomUUID(),
                userId,
                serverClock.now(),
                action,
                entityType,
                entityId,
                oldValue,
                newValue,
                reason
        );
        auditLogRepository.save(entry);
    }
}
