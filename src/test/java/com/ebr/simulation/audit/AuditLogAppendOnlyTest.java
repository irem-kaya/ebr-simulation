package com.ebr.simulation.audit;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class AuditLogAppendOnlyTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void updateOnAuditLogIsRejected() {
        UUID id = existingAuditLogId();

        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE audit_log SET action = 'TAMPER' WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("audit_log is append-only");
    }

    @Test
    void deleteOnAuditLogIsRejected() {
        UUID id = existingAuditLogId();

        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM audit_log WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("audit_log is append-only");
    }

    private UUID existingAuditLogId() {
        return jdbcTemplate.queryForObject("SELECT id FROM audit_log LIMIT 1", UUID.class);
    }
}
