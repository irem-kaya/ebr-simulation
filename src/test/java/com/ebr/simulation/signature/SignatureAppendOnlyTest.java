package com.ebr.simulation.signature;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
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
class SignatureAppendOnlyTest {

    private static final String VALID_HASH = "a".repeat(64);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void updateOnSignaturesIsRejected() {
        UUID signatureId = insertSignature(UUID.randomUUID(), "PREPARED", newUser(), VALID_HASH);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE signatures SET meaning = 'APPROVED' WHERE id = ?", signatureId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("signatures are append-only");
    }

    @Test
    void deleteOnSignaturesIsRejected() {
        UUID signatureId = insertSignature(UUID.randomUUID(), "PREPARED", newUser(), VALID_HASH);

        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM signatures WHERE id = ?", signatureId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("signatures are append-only");
    }

    @Test
    void sameMeaningTwiceOnTheSameRecordIsRejected() {
        UUID entityId = UUID.randomUUID();
        insertSignature(entityId, "PREPARED", newUser(), VALID_HASH);
        UUID otherUser = newUser();

        assertThatThrownBy(() -> insertSignature(entityId, "PREPARED", otherUser, VALID_HASH))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameUserTwiceOnTheSameRecordIsRejected() {
        UUID entityId = UUID.randomUUID();
        UUID user = newUser();
        insertSignature(entityId, "PREPARED", user, VALID_HASH);

        assertThatThrownBy(() -> insertSignature(entityId, "REVIEWED", user, VALID_HASH))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void malformedContentHashIsRejected() {
        UUID user = newUser();

        assertThatThrownBy(() -> insertSignature(UUID.randomUUID(), "PREPARED", user, "not-a-sha256"))
                .isInstanceOf(DataAccessException.class);
    }

    private UUID newUser() {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO users (id, username, password_hash, full_name, enabled, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                id, "sig-" + id.toString().substring(0, 8), "x", "Signature Test User", true,
                OffsetDateTime.now(ZoneOffset.UTC));
        return id;
    }

    private UUID insertSignature(UUID entityId, String meaning, UUID userId, String hash) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO signatures (id, entity_type, entity_id, meaning, user_id, signer_username, "
                        + "signer_full_name, signed_at, content_hash) VALUES (?, 'BATCH', ?, ?, ?, ?, ?, ?, ?)",
                id, entityId, meaning, userId, "signer", "Signer Name", OffsetDateTime.now(ZoneOffset.UTC), hash);
        return id;
    }
}