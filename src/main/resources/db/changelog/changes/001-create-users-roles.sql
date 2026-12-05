-- liquibase formatted sql

-- changeset ebr:001-create-users-roles
CREATE TABLE users (
    id UUID PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE roles (
    name VARCHAR(32) PRIMARY KEY
);

INSERT INTO roles (name) VALUES ('OPERATOR'), ('SUPERVISOR'), ('QA');

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users (id),
    role_name VARCHAR(32) NOT NULL REFERENCES roles (name),
    PRIMARY KEY (user_id, role_name)
);

CREATE INDEX idx_users_username ON users (username);
