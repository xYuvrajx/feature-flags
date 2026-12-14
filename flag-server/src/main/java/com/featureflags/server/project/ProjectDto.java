package com.featureflags.server.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ProjectDto {

    private ProjectDto() {}

    public record CreateProjectRequest(@NotBlank @Size(max = 100) String name) { }

    public record ProjectResponse(Long id, String name) { }
}
