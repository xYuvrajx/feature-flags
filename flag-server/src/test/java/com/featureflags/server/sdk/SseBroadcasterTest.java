package com.featureflags.server.sdk;

import com.featureflags.server.apikey.ApiKey;
import com.featureflags.server.flag.FlagChangedEvent;
import com.featureflags.server.project.Environment;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SseBroadcasterTest {

    private final SnapshotService snapshots = mock(SnapshotService.class);
    private final SseBroadcaster broadcaster = new SseBroadcaster(snapshots);

    @Test
    void failedFirstLoadKeepsNoConnection() {
        ApiKey apiKey = mock(ApiKey.class);
        when(apiKey.getProjectId()).thenReturn(1L);
        when(apiKey.getEnvironment()).thenReturn(Environment.PROD);
        when(snapshots.load(1L, Environment.PROD)).thenThrow(new IllegalStateException("database is down"));

        assertThatThrownBy(() -> broadcaster.connect(apiKey)).hasMessage("database is down");
        broadcaster.onFlagChanged(new FlagChangedEvent(1L, Environment.PROD));

        // a change loads the list only when someone is connected
        verify(snapshots, times(1)).load(1L, Environment.PROD);
    }
}
