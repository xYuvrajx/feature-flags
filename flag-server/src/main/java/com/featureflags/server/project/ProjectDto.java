package com.featureflags.server.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ProjectDto {

    private ProjectDto() {}

    public record CreateProjectRequest(@NotBlank @Size(max = 100) String name) {
        // " Shop " would otherwise sit next to "Shop" as a second project that looks the same
        public CreateProjectRequest {
            if (name != null) name = name.strip();
        }
    }

    public record ProjectResponse(Long id, String name) { }
}
