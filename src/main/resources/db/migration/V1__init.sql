-- Initial schema. Applied automatically by Flyway on app start and in Testcontainers tests.
CREATE TABLE IF NOT EXISTS todo (
    id         BIGSERIAL PRIMARY KEY,
    title      TEXT NOT NULL,
    completed  BOOLEAN NOT NULL DEFAULT FALSE,
    priority   TEXT NOT NULL DEFAULT 'MEDIUM' CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    due_date   DATE,
    tags       TEXT[] NOT NULL DEFAULT '{}',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- case-insensitive uniqueness: "Buy milk" and "BUY MILK" are the same todo
CREATE UNIQUE INDEX todo_title_lower_key ON todo (lower(title));
