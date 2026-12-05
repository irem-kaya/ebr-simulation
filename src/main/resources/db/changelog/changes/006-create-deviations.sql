-- liquibase formatted sql

-- changeset ebr:006-create-deviations
CREATE TABLE deviations (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES batches (id),
    step_number INTEGER NOT NULL,
    measurement_id UUID NOT NULL REFERENCES measurements (id),
    status VARCHAR(20) NOT NULL,
    opened_by UUID NOT NULL REFERENCES users (id),
    opened_at TIMESTAMPTZ NOT NULL,
    closed_by UUID REFERENCES users (id),
    closed_at TIMESTAMPTZ,
    closure_comment VARCHAR(500),
    CONSTRAINT uq_deviations_measurement UNIQUE (measurement_id),
    CONSTRAINT ck_deviations_status CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT ck_deviations_closure CHECK (
        (status = 'OPEN' AND closed_by IS NULL AND closed_at IS NULL AND closure_comment IS NULL)
        OR
        (status = 'CLOSED' AND closed_by IS NOT NULL AND closed_at IS NOT NULL AND closure_comment IS NOT NULL)
    )
);

CREATE INDEX idx_deviations_batch_id ON deviations (batch_id);

-- changeset ebr:006-deviations-protect splitStatements:false
CREATE OR REPLACE FUNCTION protect_deviations()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'deviations cannot be deleted';
    END IF;
    IF OLD.status = 'CLOSED' THEN
        RAISE EXCEPTION 'a closed deviation cannot be modified';
    END IF;
    IF NEW.id <> OLD.id OR NEW.batch_id <> OLD.batch_id OR NEW.step_number <> OLD.step_number
       OR NEW.measurement_id <> OLD.measurement_id OR NEW.opened_by <> OLD.opened_by
       OR NEW.opened_at <> OLD.opened_at THEN
        RAISE EXCEPTION 'only the closure fields of a deviation can change';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER deviations_protect_update
    BEFORE UPDATE ON deviations
    FOR EACH ROW
    EXECUTE FUNCTION protect_deviations();

CREATE TRIGGER deviations_protect_delete
    BEFORE DELETE ON deviations
    FOR EACH ROW
    EXECUTE FUNCTION protect_deviations();