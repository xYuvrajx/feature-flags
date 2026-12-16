package com.featureflags.server.apikey;

import com.featureflags.server.project.Environment;
import com.featureflags.server.project.ProjectService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
public class ApiKeyService {

    private final ApiKeyRepository apiKeys;
    private final ProjectService projectService;
    private final ApplicationEventPublisher events;
    private final SecureRandom random = new SecureRandom();

    public ApiKeyService(ApiKeyRepository apiKeys, ProjectService projectService, ApplicationEventPublisher events) {
        this.apiKeys = apiKeys;
        this.projectService = projectService;
        this.events = events;
    }

    public CreatedApiKey create(Long ownerId, Long projectId, String name, Environment environment) {
        projectService.findOwned(projectId, ownerId);

        String key = newKey(environment);
        ApiKey apiKey = apiKeys.save(new ApiKey(projectId, environment, name, hash(key)));

        return new CreatedApiKey(apiKey, key);
    }

    public List<ApiKey> list(Long ownerId, Long projectId) {
        projectService.findOwned(projectId, ownerId);

        return apiKeys.findByProjectIdOrderByCreatedAtDesc(projectId);
    }

    @Transactional
    public void revoke(Long ownerId, Long projectId, Long apiKeyId) {
        projectService.findOwned(projectId, ownerId);

        ApiKey apiKey = apiKeys.findByIdAndProjectId(apiKeyId, projectId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "API key not found"));
        if (apiKey.getRevokedAt() != null) return;

        apiKey.setRevokedAt(Instant.now());
        events.publishEvent(new ApiKeyRevokedEvent(apiKey.getId(), apiKey.getProjectId(), apiKey.getEnvironment()));
    }

    public Optional<ApiKey> findActive(String key) {
        return apiKeys.findByKeyHashAndRevokedAtIsNull(hash(key));
    }

    private String newKey(Environment environment) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);

        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return "ff_" + environment.name().toLowerCase() + "_" + secret;
    }

    private String hash(String key) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public record CreatedApiKey(ApiKey apiKey, String key) { }
}
