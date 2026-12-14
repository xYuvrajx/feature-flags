ALTER TABLE projects
    RENAME CONSTRAINT projects_owner_id_name_key TO uq_projects_owner_name;
