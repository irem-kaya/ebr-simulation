-- liquibase formatted sql

-- changeset ebr:004-create-batches
CREATE TABLE batches (
    id UUID PRIMARY KEY,
    lot_number VARCHAR(60) NOT NULL,
    recipe_id UUID NOT NULL REFERENCES master_recipes (id),
    status VARCHAR(20) NOT NULL,
    created_by UUID NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_batches_lot_number UNIQUE (lot_number)
);

CREATE TABLE batch_step_records (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES batches (id),
    master_step_id UUID NOT NULL REFERENCES master_steps (id),
    step_number INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL,
    completed_by UUID REFERENCES users (id),
    completed_at TIMESTAMPTZ,
    CONSTRAINT uq_batch_step_records_batch_step UNIQUE (batch_id, step_number)
);

CREATE TABLE measurements (
    id UUID PRIMARY KEY,
    step_record_id UUID NOT NULL REFERENCES batch_step_records (id),
    measured_value NUMERIC(18, 6) NOT NULL,
    unit VARCHAR(40) NOT NULL,
    result VARCHAR(20) NOT NULL,
    corrects_measurement_id UUID REFERENCES measurements (id),
    correction_reason VARCHAR(500),
    recorded_by UUID NOT NULL REFERENCES users (id),
    recorded_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_measurements_correction_reason
        CHECK (corrects_measurement_id IS NULL OR correction_reason IS NOT NULL)
);

CREATE INDEX idx_batch_step_records_batch_id ON batch_step_records (batch_id);
CREATE INDEX idx_measurements_step_record_id ON measurements (step_record_id);