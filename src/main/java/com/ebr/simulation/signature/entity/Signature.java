package com.ebr.simulation.signature.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * An electronic signature. Append-only: the database rejects UPDATE and DELETE.
 * contentHash is the SHA-256 of the signed record at signing time, so later changes to the record are detectable.
 */
@Entity
@Immutable
@Table(name = "signatures")
public class Signature {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 20)
    private SignableType entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SignatureMeaning meaning;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "signer_username", nullable = false, length = 50)
    private String signerUsername;

    @Column(name = "signer_full_name", nullable = false, length = 120)
    private String signerFullName;

    @Column(name = "signed_at", nullable = false)
    private Instant signedAt;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(length = 500)
    private String comment;

    protected Signature() {
    }

    public Signature(
            UUID id,
            SignableType entityType,
            UUID entityId,
            SignatureMeaning meaning,
            UUID userId,
            String signerUsername,
            String signerFullName,
            Instant signedAt,
            String contentHash,
            String comment
    ) {
        this.id = id;
        this.entityType = entityType;
        this.entityId = entityId;
        this.meaning = meaning;
        this.userId = userId;
        this.signerUsername = signerUsername;
        this.signerFullName = signerFullName;
        this.signedAt = signedAt;
        this.contentHash = contentHash;
        this.comment = comment;
    }

    public UUID getId() { return id; }
    public SignableType getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public SignatureMeaning getMeaning() { return meaning; }
    public UUID getUserId() { return userId; }
    public String getSignerUsername() { return signerUsername; }
    public String getSignerFullName() { return signerFullName; }
    public Instant getSignedAt() { return signedAt; }
    public String getContentHash() { return contentHash; }
    public String getComment() { return comment; }
}