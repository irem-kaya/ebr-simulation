-- liquibase formatted sql

-- changeset ebr:007-create-signatures splitStatements:false
CREATE TABLE signatures (
    id UUID PRIMARY KEY,
    entity_type VARCHAR(20) NOT NULL,
    entity_id UUID NOT NULL,
    meaning VARCHAR(20) NOT NULL,
    user_id UUID NOT NULL REFERENCES users (id),
    signer_username VARCHAR(50) NOT NULL,
    signer_full_name VARCHAR(120) NOT NULL,
    signed_at TIMESTAMPTZ NOT NULL,
    content_hash CHAR(64) NOT NULL,
    comment VARCHAR(500),
    CONSTRAINT ck_signatures_entity_type CHECK (entity_type IN ('BATCH', 'DEVIATION')),
    CONSTRAINT ck_signatures_meaning CHECK (meaning IN ('PREPARED', 'REVIEWED', 'APPROVED')),
    CONSTRAINT ck_signatures_hash CHECK (content_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT uq_signatures_meaning UNIQUE (entity_type, entity_id, meaning),
    CONSTRAINT uq_signatures_signer UNIQUE (entity_type, entity_id, user_id)
);

CREATE INDEX idx_signatures_entity ON signatures (entity_type, entity_id);

CREATE OR REPLACE FUNCTION prevent_signature_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'signatures are append-only: % is not allowed', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER signatures_no_update
    BEFORE UPDATE ON signatures
    FOR EACH ROW
    EXECUTE FUNCTION prevent_signature_mutation();

CREATE TRIGGER signatures_no_delete
    BEFORE DELETE ON signatures
    FOR EACH ROW
    EXECUTE FUNCTION prevent_signature_mutation();