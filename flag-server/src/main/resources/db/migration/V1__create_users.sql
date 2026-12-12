CREATE TABLE users (
   id            BIGSERIAL    PRIMARY KEY,          -- auto-increment id
   email         VARCHAR(255) NOT NULL UNIQUE,      -- login, no duplicates
   password_hash VARCHAR(255) NOT NULL,             -- never the plain password
   created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);