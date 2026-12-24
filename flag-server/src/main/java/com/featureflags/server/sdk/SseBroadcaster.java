package com.featureflags.server.sdk;

import com.featureflags.server.apikey.ApiKey;
import com.featureflags.server.apikey.ApiKeyRepository;
import com.featureflags.server.apikey.ApiKeyRevokedEvent;
import com.featureflags.server.flag.FlagChangedEvent;
import com.featureflags.server.project.Environment;
import com.featureflags.server.sdk.SdkDto.SdkFlagResponse;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class SseBroadcaster {

    private final SnapshotService snapshotService;
    private final ApiKeyRepository apiKeys;
    private final Map<Topic, Set<Connection>> connections = new ConcurrentHashMap<>();

    public SseBroadcaster(SnapshotService snapshotService, ApiKeyRepository apiKeys) {
        this.snapshotService = snapshotService;
        this.apiKeys = apiKeys;
    }

    public SseEmitter connect(ApiKey apiKey) {
        Topic topic = new Topic(apiKey.getProjectId(), apiKey.getEnvironment());
        Connection connection = new Connection(topic, apiKey.getId(), new SseEmitter(0L));

        connections.computeIfAbsent(topic, key -> ConcurrentHashMap.newKeySet()).add(connection);
        connection.emitter().onCompletion(() -> remove(connection));

        try {
            // a key revoked before the connection was added had nothing to close
            if (!apiKeys.existsByIdAndRevokedAtIsNull(apiKey.getId())) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing, invalid or revoked API key");
            }

            // holds the lock from load to send: a newer push can't overtake this list
            synchronized (connection) {
                List<SdkFlagResponse> flags = snapshotService.load(topic.projectId(), topic.environment());
                send(connection, SseEmitter.event().name("flags").data(flags));
            }
        } catch (RuntimeException ex) {
            // onCompletion never runs for an emitter that isn't returned
            remove(connection);
            throw ex;
        }
        return connection.emitter();
    }

    // FlagService.create publishes outside a transaction
    @TransactionalEventListener(fallbackExecution = true)
    public void onFlagChanged(FlagChangedEvent event) {
        Set<Connection> listeners = connections.getOrDefault(new Topic(event.projectId(), event.environment()), Set.of());
        if (listeners.isEmpty()) return;

        List<SdkFlagResponse> flags = snapshotService.load(event.projectId(), event.environment());
        for (Connection connection : listeners) {
            send(connection, SseEmitter.event().name("flags").data(flags));
        }
    }

    @TransactionalEventListener
    public void onApiKeyRevoked(ApiKeyRevokedEvent event) {
        Topic topic = new Topic(event.projectId(), event.environment());
        Set<Connection> listeners = connections.getOrDefault(topic, Set.of());
        for (Connection connection : listeners) {
            if (!connection.apiKeyId().equals(event.apiKeyId())) continue;
            listeners.remove(connection);
            connection.emitter().complete();
        }
    }

    @Scheduled(fixedRate = 25, timeUnit = TimeUnit.SECONDS)
    public void ping() {
        for (Set<Connection> listeners : connections.values()) {
            for (Connection connection : listeners) {
                send(connection, SseEmitter.event().comment("ping"));
            }
        }
    }

    // open streams would hold up shutdown until the graceful-shutdown timeout
    @EventListener(ContextClosedEvent.class)
    public void closeAll() {
        for (Set<Connection> listeners : connections.values()) {
            for (Connection connection : listeners) {
                connection.emitter().complete();
            }
        }
    }

    private void send(Connection connection, SseEventBuilder event) {
        synchronized (connection) {
            try {
                connection.emitter().send(event);
            } catch (IOException | IllegalStateException ex) {
                remove(connection);
            }
        }
    }

    private void remove(Connection connection) {
        connections.get(connection.topic()).remove(connection);
    }

    private record Topic(Long projectId, Environment environment) { }

    private record Connection(Topic topic, Long apiKeyId, SseEmitter emitter) { }
}
