-- liquibase formatted sql

-- changeset ebr:005-measurements-immutable splitStatements:false
CREATE OR REPLACE FUNCTION prevent_measurement_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'measurements are immutable: % is not allowed, record a correction instead', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER measurements_no_update
    BEFORE UPDATE ON measurements
    FOR EACH ROW
    EXECUTE FUNCTION prevent_measurement_mutation();

CREATE TRIGGER measurements_no_delete
    BEFORE DELETE ON measurements
    FOR EACH ROW
    EXECUTE FUNCTION prevent_measurement_mutation();