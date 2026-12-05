-- liquibase formatted sql

-- changeset ebr:003-create-master-recipes
CREATE TABLE master_recipes (
    id UUID PRIMARY KEY,
    product_name VARCHAR(200) NOT NULL,
    version INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_by UUID NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL,
    approved_by UUID REFERENCES users (id),
    approved_at TIMESTAMPTZ,
    CONSTRAINT uq_master_recipes_product_version UNIQUE (product_name, version)
);

CREATE TABLE master_steps (
    id UUID PRIMARY KEY,
    recipe_id UUID NOT NULL REFERENCES master_recipes (id),
    step_number INTEGER NOT NULL,
    instruction TEXT NOT NULL,
    requires_measurement BOOLEAN NOT NULL DEFAULT FALSE,
    parameter_name VARCHAR(120),
    unit VARCHAR(40),
    lower_limit NUMERIC(18, 6),
    upper_limit NUMERIC(18, 6),
    created_by UUID NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_master_steps_recipe_number UNIQUE (recipe_id, step_number)
);

CREATE INDEX idx_master_steps_recipe_id ON master_steps (recipe_id);
