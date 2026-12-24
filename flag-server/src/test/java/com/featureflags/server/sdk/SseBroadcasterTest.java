package com.featureflags.server.sdk;

import com.featureflags.server.apikey.ApiKey;
import com.featureflags.server.apikey.ApiKeyRepository;
import com.featureflags.server.apikey.ApiKeyRevokedEvent;
import com.featureflags.server.flag.FlagChangedEvent;
import com.featureflags.server.project.Environment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SseBroadcasterTest {

    private final SnapshotService snapshots = mock(SnapshotService.class);
    private final ApiKeyRepository apiKeys = mock(ApiKeyRepository.class);
    private final SseBroadcaster broadcaster = new SseBroadcaster(snapshots, apiKeys);
    private final ApiKey apiKey = mock(ApiKey.class);

    @BeforeEach
    void setUp() {
        when(apiKey.getId()).thenReturn(5L);
        when(apiKey.getProjectId()).thenReturn(1L);
        when(apiKey.getEnvironment()).thenReturn(Environment.PROD);
        when(apiKeys.existsByIdAndRevokedAtIsNull(5L)).thenReturn(true);
    }

    @Test
    void failedFirstLoadKeepsNoConnection() {
        when(snapshots.load(1L, Environment.PROD)).thenThrow(new IllegalStateException("database is down"));

        assertThatThrownBy(() -> broadcaster.connect(apiKey)).hasMessage("database is down");
        broadcaster.onFlagChanged(new FlagChangedEvent(1L, Environment.PROD));

        // a change loads the list only when someone is connected
        verify(snapshots, times(1)).load(1L, Environment.PROD);
    }

    @Test
    void keyRevokedWhileConnecting() {
        when(apiKeys.existsByIdAndRevokedAtIsNull(5L)).thenAnswer(call -> {
            broadcaster.onApiKeyRevoked(new ApiKeyRevokedEvent(5L, 1L, Environment.PROD));
            return false;
        });

        assertThatThrownBy(() -> broadcaster.connect(apiKey))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        broadcaster.onFlagChanged(new FlagChangedEvent(1L, Environment.PROD));

        verifyNoInteractions(snapshots);
    }
}
