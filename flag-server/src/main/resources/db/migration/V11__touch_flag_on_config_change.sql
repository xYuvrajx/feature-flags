-- A switch or a rules save only writes flag_configs; move the flag's updated_at too.
CREATE FUNCTION touch_flag() RETURNS trigger AS $$
BEGIN
   UPDATE flags SET updated_at = now() WHERE id = NEW.flag_id;
   RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_flag_configs_touch_flag
   AFTER INSERT OR UPDATE ON flag_configs
   FOR EACH ROW EXECUTE FUNCTION touch_flag();
