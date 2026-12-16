package com.featureflags.server.sdk;

import com.featureflags.server.apikey.ApiKey;
import com.featureflags.server.sdk.SdkDto.SdkFlagResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/sdk/v1")
public class SdkController {

    private final SnapshotService snapshotService;
    private final SseBroadcaster broadcaster;

    public SdkController(SnapshotService snapshotService, SseBroadcaster broadcaster) {
        this.snapshotService = snapshotService;
        this.broadcaster = broadcaster;
    }

    @GetMapping("/flags")
    ResponseEntity<List<SdkFlagResponse>> flags(@AuthenticationPrincipal ApiKey apiKey) {
        List<SdkFlagResponse> response = snapshotService.load(apiKey.getProjectId(), apiKey.getEnvironment());
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @GetMapping("/stream")
    ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal ApiKey apiKey) {
        SseEmitter response = broadcaster.connect(apiKey);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
