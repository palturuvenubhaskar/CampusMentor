-- Phase 0 baseline migration.
-- Feature tables are added by later phases through versioned migrations only.
CREATE TABLE app_metadata (
    key        TEXT PRIMARY KEY,
    value      TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO app_metadata (key, value)
VALUES ('schema_baseline', 'phase-0');
