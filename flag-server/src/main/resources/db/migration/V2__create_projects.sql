CREATE TABLE projects (
   id         BIGSERIAL    PRIMARY KEY,
   owner_id   BIGINT       NOT NULL REFERENCES users (id),   -- the user who created it
   name       VARCHAR(100) NOT NULL,
   created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
   UNIQUE (owner_id, name)                                   -- one user can't have two projects with the same name
);
