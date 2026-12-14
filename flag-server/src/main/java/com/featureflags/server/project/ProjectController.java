package com.featureflags.server.project;

import com.featureflags.server.project.ProjectDto.CreateProjectRequest;
import com.featureflags.server.project.ProjectDto.ProjectResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateProjectRequest request) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        Project project = projectService.create(ownerId, request.name());
        ProjectResponse response = new ProjectResponse(project.getId(), project.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    ResponseEntity<List<ProjectResponse>> list(@AuthenticationPrincipal Jwt jwt) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        List<ProjectResponse> response = projectService.list(ownerId).stream()
                .map(project -> new ProjectResponse(project.getId(), project.getName()))
                .toList();
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @GetMapping("/{id}")
    ResponseEntity<ProjectResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        Project project = projectService.findOwned(id, ownerId);
        ProjectResponse response = new ProjectResponse(project.getId(), project.getName());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
