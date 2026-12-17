package com.featureflags.server.apikey;

import com.featureflags.server.project.Environment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ApiKeyDto {

    private ApiKeyDto() {}

    public record CreateApiKeyRequest(
            @NotBlank
            @Size(max = 100)
            String name,

            @NotNull
            Environment environment
    ) {
        public CreateApiKeyRequest {
            if (name != null) name = name.strip();
        }
    }

    public record CreatedApiKeyResponse(Long id, String name, Environment environment, String key) { }

    public record ApiKeyResponse(
            Long id,
            String name,
            Environment environment,
            Instant createdAt,
            Instant revokedAt
    ) { }
}
