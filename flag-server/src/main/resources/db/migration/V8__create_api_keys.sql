CREATE TABLE api_keys (
   id          BIGSERIAL    PRIMARY KEY,
   project_id  BIGINT       NOT NULL REFERENCES projects (id),
   environment VARCHAR(10)  NOT NULL CHECK (environment IN ('DEV', 'PROD')),
   name        VARCHAR(100) NOT NULL,
   key_hash    VARCHAR(64)  NOT NULL UNIQUE,
   revoked_at  TIMESTAMPTZ,
   created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
   updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TRIGGER trg_api_keys_updated_at
   BEFORE UPDATE ON api_keys
   FOR EACH ROW EXECUTE FUNCTION set_updated_at();
