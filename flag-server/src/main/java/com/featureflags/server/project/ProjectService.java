package com.featureflags.server.project;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProjectService {

    private final ProjectRepository projects;

    public ProjectService(ProjectRepository projects) {
        this.projects = projects;
    }

    public Project create(Long ownerId, String name) {
        try {
            return projects.save(new Project(ownerId, name));
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cause
                    && Project.UNIQUE_OWNER_NAME.equals(cause.getConstraintName())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Project name already exists");
            }
            throw ex;
        }
    }

    public List<Project> list(Long ownerId) {
        return projects.findByOwnerIdOrderByName(ownerId);
    }

    public Project findOwned(Long id, Long ownerId) {
        return projects.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }
}
