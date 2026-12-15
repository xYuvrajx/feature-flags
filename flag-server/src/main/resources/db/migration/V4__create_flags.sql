CREATE TABLE flags (
   id          BIGSERIAL    PRIMARY KEY,
   project_id  BIGINT       NOT NULL REFERENCES projects (id),
   key         VARCHAR(100) NOT NULL,
   description VARCHAR(255),
   created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
   CONSTRAINT uq_flags_project_key UNIQUE (project_id, key)
);

CREATE TABLE flag_configs (
   flag_id     BIGINT      NOT NULL REFERENCES flags (id),
   environment VARCHAR(10) NOT NULL CHECK (environment IN ('DEV', 'PROD')),
   enabled     BOOLEAN     NOT NULL,
   PRIMARY KEY (flag_id, environment)
);
