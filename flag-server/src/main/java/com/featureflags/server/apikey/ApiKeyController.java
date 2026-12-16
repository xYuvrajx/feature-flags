package com.featureflags.server.apikey;

import com.featureflags.server.apikey.ApiKeyDto.ApiKeyResponse;
import com.featureflags.server.apikey.ApiKeyDto.CreateApiKeyRequest;
import com.featureflags.server.apikey.ApiKeyDto.CreatedApiKeyResponse;
import com.featureflags.server.apikey.ApiKeyService.CreatedApiKey;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/api-keys")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    public ApiKeyController(ApiKeyService apiKeyService) {
        this.apiKeyService = apiKeyService;
    }

    @PostMapping
    ResponseEntity<CreatedApiKeyResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long projectId, @Valid @RequestBody CreateApiKeyRequest request) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        CreatedApiKey created = apiKeyService.create(ownerId, projectId, request.name(), request.environment());
        ApiKey apiKey = created.apiKey();
        CreatedApiKeyResponse response = new CreatedApiKeyResponse(apiKey.getId(), apiKey.getName(), apiKey.getEnvironment(), created.key());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    ResponseEntity<List<ApiKeyResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long projectId) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        List<ApiKeyResponse> response = apiKeyService.list(ownerId, projectId).stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @DeleteMapping("/{apiKeyId}")
    ResponseEntity<Void> revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable Long projectId, @PathVariable Long apiKeyId) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        apiKeyService.revoke(ownerId, projectId, apiKeyId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private ApiKeyResponse toResponse(ApiKey apiKey) {
        return new ApiKeyResponse(apiKey.getId(), apiKey.getName(), apiKey.getEnvironment(), apiKey.getCreatedAt(), apiKey.getRevokedAt());
    }
}
