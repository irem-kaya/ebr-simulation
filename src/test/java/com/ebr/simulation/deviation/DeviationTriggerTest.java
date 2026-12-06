package com.ebr.simulation.deviation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ebr.simulation.support.DbFixtures;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class DeviationTriggerTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private DbFixtures fx;
    private DbFixtures.Chain chain;
    private UUID measurementId;
    private UUID deviationId;

    @BeforeEach
    void setUp() {
        fx = new DbFixtures(jdbcTemplate);
        chain = fx.chain();
        measurementId = fx.measurement(chain.stepRecordId(), chain.userId(), "520", "OUT_OF_LIMITS");
        deviationId = fx.openDeviation(chain.batchId(), measurementId, chain.userId());
    }

    @Test
    void deleteOnDeviationsIsRejected() {
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM deviations WHERE id = ?", deviationId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("deviations cannot be deleted");
    }

    @Test
    void openingFieldsCannotBeChanged() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE deviations SET step_number = 99 WHERE id = ?", deviationId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("only the closure fields of a deviation can change");
    }

    @Test
    void closingAnOpenDeviationIsAllowed() {
        assertThat(close()).isEqualTo(1);
    }

    @Test
    void aClosedDeviationCannotBeModified() {
        close();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE deviations SET closure_comment = 'changed' WHERE id = ?", deviationId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("a closed deviation cannot be modified");
    }

    @Test
    void closingWithoutACommentIsRejected() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE deviations SET status = 'CLOSED', closed_by = ?, closed_at = ? WHERE id = ?",
                chain.userId(), OffsetDateTime.now(ZoneOffset.UTC), deviationId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void secondDeviationForTheSameMeasurementIsRejected() {
        assertThatThrownBy(() -> fx.openDeviation(chain.batchId(), measurementId, chain.userId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private int close() {
        return jdbcTemplate.update(
                "UPDATE deviations SET status = 'CLOSED', closed_by = ?, closed_at = ?, "
                        + "closure_comment = 'Investigated, no impact' WHERE id = ?",
                chain.userId(), OffsetDateTime.now(ZoneOffset.UTC), deviationId);
    }
}