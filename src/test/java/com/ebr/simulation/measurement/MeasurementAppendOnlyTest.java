package com.ebr.simulation.measurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ebr.simulation.support.DbFixtures;
import java.math.BigDecimal;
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
class MeasurementAppendOnlyTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private DbFixtures fx;

    @BeforeEach
    void setUp() {
        fx = new DbFixtures(jdbcTemplate);
    }

    @Test
    void updateOnMeasurementsIsRejected() {
        DbFixtures.Chain c = fx.chain();
        UUID id = fx.measurement(c.stepRecordId(), c.userId(), "500", "WITHIN_LIMITS");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE measurements SET measured_value = 0 WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("measurements are immutable");
    }

    @Test
    void deleteOnMeasurementsIsRejected() {
        DbFixtures.Chain c = fx.chain();
        UUID id = fx.measurement(c.stepRecordId(), c.userId(), "500", "WITHIN_LIMITS");

        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM measurements WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("measurements are immutable");
    }

    @Test
    void correctionIsANewRowAndTheOriginalValueStaysUntouched() {
        DbFixtures.Chain c = fx.chain();
        UUID originalId = fx.measurement(c.stepRecordId(), c.userId(), "520", "OUT_OF_LIMITS");

        fx.correction(c.stepRecordId(), c.userId(), originalId, "500", "WITHIN_LIMITS", "Scale was not tared");

        BigDecimal stored = jdbcTemplate.queryForObject(
                "SELECT measured_value FROM measurements WHERE id = ?", BigDecimal.class, originalId);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM measurements WHERE step_record_id = ?", Integer.class, c.stepRecordId());
        assertThat(stored).isEqualByComparingTo("520");
        assertThat(rows).isEqualTo(2);
    }

    @Test
    void correctionWithoutReasonIsRejected() {
        DbFixtures.Chain c = fx.chain();
        UUID originalId = fx.measurement(c.stepRecordId(), c.userId(), "520", "OUT_OF_LIMITS");

        assertThatThrownBy(() -> fx.correction(
                c.stepRecordId(), c.userId(), originalId, "500", "WITHIN_LIMITS", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}