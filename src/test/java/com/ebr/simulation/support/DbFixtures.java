package com.ebr.simulation.support;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Inserts the minimum rows needed to test database triggers and constraints with plain SQL. */
public class DbFixtures {

    public record Chain(UUID userId, UUID batchId, UUID stepRecordId) {
    }

    private final JdbcTemplate jdbc;

    public DbFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static OffsetDateTime now() {
        return OffsetDateTime.now(ZoneOffset.UTC);
    }

    public UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO users (id, username, password_hash, full_name, enabled, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                id, "fx-" + id.toString().substring(0, 8), "x", "Fixture User", true, now());
        return id;
    }

    /** Creates a user, a recipe with one step, a batch and one step record. */
    public Chain chain() {
        UUID userId = user();
        UUID recipeId = UUID.randomUUID();
        jdbc.update("INSERT INTO master_recipes (id, product_name, version, status, created_by, created_at) "
                + "VALUES (?, ?, 1, 'APPROVED', ?, ?)", recipeId, "Fixture " + recipeId, userId, now());
        UUID masterStepId = UUID.randomUUID();
        jdbc.update("INSERT INTO master_steps (id, recipe_id, step_number, instruction, requires_measurement, "
                + "parameter_name, unit, lower_limit, upper_limit, created_by, created_at) "
                + "VALUES (?, ?, 1, 'Weigh', TRUE, 'Weight', 'g', 498, 502, ?, ?)",
                masterStepId, recipeId, userId, now());
        UUID batchId = UUID.randomUUID();
        jdbc.update("INSERT INTO batches (id, lot_number, recipe_id, status, created_by, created_at) "
                + "VALUES (?, ?, ?, 'PENDING_REVIEW', ?, ?)", batchId, "LOT-" + batchId, recipeId, userId, now());
        UUID stepRecordId = UUID.randomUUID();
        jdbc.update("INSERT INTO batch_step_records (id, batch_id, master_step_id, step_number, status, "
                + "completed_by, completed_at) VALUES (?, ?, ?, 1, 'COMPLETED', ?, ?)",
                stepRecordId, batchId, masterStepId, userId, now());
        return new Chain(userId, batchId, stepRecordId);
    }

    public UUID measurement(UUID stepRecordId, UUID userId, String value, String result) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO measurements (id, step_record_id, measured_value, unit, result, recorded_by, "
                + "recorded_at) VALUES (?, ?, ?, 'g', ?, ?, ?)",
                id, stepRecordId, new BigDecimal(value), result, userId, now());
        return id;
    }

    public UUID correction(UUID stepRecordId, UUID userId, UUID originalId, String value, String result,
            String reason) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO measurements (id, step_record_id, measured_value, unit, result, "
                + "corrects_measurement_id, correction_reason, recorded_by, recorded_at) "
                + "VALUES (?, ?, ?, 'g', ?, ?, ?, ?, ?)",
                id, stepRecordId, new BigDecimal(value), result, originalId, reason, userId, now());
        return id;
    }

    public UUID openDeviation(UUID batchId, UUID measurementId, UUID userId) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO deviations (id, batch_id, step_number, measurement_id, status, opened_by, "
                + "opened_at) VALUES (?, ?, 1, ?, 'OPEN', ?, ?)", id, batchId, measurementId, userId, now());
        return id;
    }
}