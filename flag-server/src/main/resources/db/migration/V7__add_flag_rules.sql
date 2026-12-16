ALTER TABLE flag_configs ADD COLUMN rules JSONB NOT NULL CHECK (jsonb_typeof(rules) = 'array')
