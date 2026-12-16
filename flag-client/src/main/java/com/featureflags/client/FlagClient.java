package com.featureflags.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class FlagClient implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(FlagClient.class);
    private static final URI FLAGS_URI = URI.create("http://localhost:8080/sdk/v1/flags");
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(30);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final String apiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final JsonMapper jsonMapper = new JsonMapper();
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "flag-client-poll");
        thread.setDaemon(true);
        return thread;
    });

    private volatile Map<String, Flag> flagsByKey = Map.of();

    public FlagClient(String apiKey) {
        this.apiKey = apiKey;
    }

    public void start() {
        refresh();

        long delay = POLL_INTERVAL.toMillis();
        poller.scheduleWithFixedDelay(this::refresh, delay, delay, TimeUnit.MILLISECONDS);
    }

    public boolean isEnabled(String flagKey, FlagContext context) {
        Flag flag = flagsByKey.get(flagKey);
        return RuleEvaluator.isEnabled(flag, context);
    }

    @Override
    public void close() {
        poller.shutdownNow();
        http.shutdownNow();
    }

    private void refresh() {
        Optional<List<Flag>> fetched = fetch();
        if (fetched.isEmpty()) return;

        Map<String, Flag> byKey = new HashMap<>();
        for (Flag flag : fetched.get()) {
            byKey.put(flag.key(), flag);
        }
        flagsByKey = byKey;
    }

    private Optional<List<Flag>> fetch() {
        HttpRequest.Builder builder = HttpRequest.newBuilder(FLAGS_URI);
        builder.header("Authorization", "Bearer " + apiKey);
        builder.timeout(TIMEOUT);
        HttpRequest request = builder.build();

        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Could not load flags: HTTP {}", response.statusCode());
                return Optional.empty();
            }

            List<Flag> flags = jsonMapper.readValue(response.body(), new TypeReference<List<Flag>>() {});
            return Optional.of(flags);
        } catch (IOException | JacksonException ex) {
            log.warn("Could not load flags: {}", ex.toString());
            return Optional.empty();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
