package com.featureflags.server.flag;

import com.featureflags.server.flag.FlagDto.CreateFlagRequest;
import com.featureflags.server.flag.FlagDto.FlagResponse;
import com.featureflags.server.flag.FlagDto.UpdateFlagConfigRequest;
import com.featureflags.server.project.Environment;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/projects/{projectId}/flags")
public class FlagController {

    private final FlagService flagService;

    public FlagController(FlagService flagService) {
        this.flagService = flagService;
    }

    @PostMapping
    ResponseEntity<FlagResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long projectId, @Valid @RequestBody CreateFlagRequest request) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        Flag flag = flagService.create(ownerId, projectId, request.key(), request.description());
        FlagResponse response = toResponse(flag);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    ResponseEntity<List<FlagResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long projectId) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        List<FlagResponse> response = flagService.list(ownerId, projectId).stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PutMapping("/{flagId}/environments/{environment}")
    ResponseEntity<FlagResponse> setEnabled(@AuthenticationPrincipal Jwt jwt, @PathVariable Long projectId, @PathVariable Long flagId,
                                            @PathVariable Environment environment, @Valid @RequestBody UpdateFlagConfigRequest request) {
        Long ownerId = Long.valueOf(jwt.getSubject());
        Flag flag = flagService.setEnabled(ownerId, projectId, flagId, environment, request.enabled());
        FlagResponse response = toResponse(flag);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    private FlagResponse toResponse(Flag flag) {
        Map<Environment, Boolean> enabled = new EnumMap<>(Environment.class);
        flag.getConfigs().forEach((environment, config) -> enabled.put(environment, config.isEnabled()));

        return new FlagResponse(flag.getId(), flag.getKey(), flag.getDescription(), enabled);
    }
}
