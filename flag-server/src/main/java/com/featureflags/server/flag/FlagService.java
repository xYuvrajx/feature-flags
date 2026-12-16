package com.featureflags.server.flag;

import com.featureflags.server.project.Environment;
import com.featureflags.server.project.ProjectService;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class FlagService {

    private final FlagRepository flags;
    private final ProjectService projectService;
    private final ApplicationEventPublisher events;

    public FlagService(FlagRepository flags, ProjectService projectService, ApplicationEventPublisher events) {
        this.flags = flags;
        this.projectService = projectService;
        this.events = events;
    }

    public Flag create(Long ownerId, Long projectId, String key, String description) {
        projectService.findOwned(projectId, ownerId);

        try {
            Flag flag = flags.save(new Flag(projectId, key, description));
            for (Environment environment : Environment.values()) {
                events.publishEvent(new FlagChangedEvent(projectId, environment));
            }
            return flag;
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cause
                    && Flag.UNIQUE_PROJECT_KEY.equals(cause.getConstraintName())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Flag key already exists in this project");
            }
            throw ex;
        }
    }

    public List<Flag> list(Long ownerId, Long projectId) {
        projectService.findOwned(projectId, ownerId);

        return flags.findByProjectIdOrderByKey(projectId);
    }

    @Transactional
    public Flag setEnabled(Long ownerId, Long projectId, Long flagId, Environment environment, boolean enabled) {
        projectService.findOwned(projectId, ownerId);

        Flag flag = flags.findByIdAndProjectId(flagId, projectId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flag not found"));

        FlagConfig config = flag.getConfigs().get(environment);
        config.setEnabled(enabled);

        events.publishEvent(new FlagChangedEvent(projectId, environment));
        return flag;
    }

    @Transactional
    public Flag setRules(Long ownerId, Long projectId, Long flagId, Environment environment, List<Rule> rules) {
        projectService.findOwned(projectId, ownerId);

        Flag flag = flags.findByIdAndProjectId(flagId, projectId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flag not found"));

        FlagConfig config = flag.getConfigs().get(environment);
        config.setRules(rules);

        events.publishEvent(new FlagChangedEvent(projectId, environment));
        return flag;
    }
}
