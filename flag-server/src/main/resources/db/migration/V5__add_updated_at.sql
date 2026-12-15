-- For existing rows, created_at is the only known timestamp.
ALTER TABLE users ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now();
UPDATE users SET updated_at = created_at;

ALTER TABLE projects ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now();
UPDATE projects SET updated_at = created_at;

ALTER TABLE flags ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now();
UPDATE flags SET updated_at = created_at;
