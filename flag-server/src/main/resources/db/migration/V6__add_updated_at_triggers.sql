CREATE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
   NEW.updated_at = now();
   RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_users_updated_at
   BEFORE UPDATE ON users
   FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_projects_updated_at
   BEFORE UPDATE ON projects
   FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_flags_updated_at
   BEFORE UPDATE ON flags
   FOR EACH ROW EXECUTE FUNCTION set_updated_at();
