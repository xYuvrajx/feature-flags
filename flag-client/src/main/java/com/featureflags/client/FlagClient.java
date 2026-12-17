package com.featureflags.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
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
import java.util.stream.Stream;

public class FlagClient implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(FlagClient.class);
    private static final String DEFAULT_SERVER_URL = System.getenv().getOrDefault("FLAG_SERVER_URL", "https://feature-flags-server-bnsj.onrender.com");
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(30);
    private static final Duration RECONNECT_DELAY = Duration.ofSeconds(5);
    private static final Duration MAX_SILENCE = Duration.ofSeconds(60);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final URI flagsUri;
    private final URI streamUri;
    private final String apiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final JsonMapper jsonMapper = new JsonMapper();
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "flag-client-poll");
        thread.setDaemon(true);
        return thread;
    });
    private final Thread streamThread = new Thread(this::listen, "flag-client-stream");

    private volatile Map<String, Flag> flagsByKey = Map.of();
    private long flagsAskedAt = Long.MIN_VALUE;
    private volatile long lastLineAt;
    private volatile boolean closed;

    public FlagClient(String apiKey) {
        this(DEFAULT_SERVER_URL, apiKey);
    }

    public FlagClient(String serverUrl, String apiKey) {
        // "http://host/" would give "http://host//sdk/v1/flags", which the server doesn't see as /sdk/**
        String baseUrl = serverUrl.replaceAll("/+$", "");
        this.flagsUri = URI.create(baseUrl + "/sdk/v1/flags");
        this.streamUri = URI.create(baseUrl + "/sdk/v1/stream");
        this.apiKey = apiKey;
        streamThread.setDaemon(true);
    }

    public void start() {
        refresh();
        if (closed) return;

        long delay = POLL_INTERVAL.toMillis();
        poller.scheduleWithFixedDelay(this::refresh, delay, delay, TimeUnit.MILLISECONDS);
        poller.scheduleWithFixedDelay(this::checkStream, delay, delay, TimeUnit.MILLISECONDS);
        streamThread.start();
    }

    public boolean isEnabled(String flagKey, FlagContext context) {
        Flag flag = flagsByKey.get(flagKey);
        return RuleEvaluator.isEnabled(flag, context);
    }

    @Override
    public void close() {
        closed = true;
        poller.shutdownNow();
        streamThread.interrupt();
        http.shutdownNow();
    }

    private void refresh() {
        long askedAt = System.nanoTime();
        Optional<List<Flag>> fetched = fetch();
        if (fetched.isEmpty()) return;

        replaceFlags(fetched.get(), askedAt);
    }

    // The poll and the stream both bring the whole list. A poll answer can arrive after a newer
    // stream event, so a list asked for before the one we have is dropped instead of undoing that change.
    private synchronized void replaceFlags(List<Flag> flags, long askedAt) {
        if (askedAt < flagsAskedAt) return;
        flagsAskedAt = askedAt;

        Map<String, Flag> byKey = new HashMap<>();
        for (Flag flag : flags) {
            byKey.put(flag.key(), flag);
        }
        flagsByKey = byKey;
    }

    private Optional<List<Flag>> fetch() {
        HttpRequest.Builder builder = HttpRequest.newBuilder(flagsUri);
        builder.header("Authorization", "Bearer " + apiKey);
        builder.timeout(TIMEOUT);
        HttpRequest request = builder.build();

        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401) {
                stopForRefusedKey();
                return Optional.empty();
            }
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

    // The server pings every 25 s, so a minute without a single line means the connection is dead
    private void checkStream() {
        boolean silent = System.nanoTime() - lastLineAt > MAX_SILENCE.toNanos();
        if (!silent) return;

        log.warn("Flag stream silent for {} s, reconnecting", MAX_SILENCE.toSeconds());
        streamThread.interrupt();
    }

    private void listen() {
        while (!closed) {
            readStream();
            if (closed) return;

            // checkStream() ends a dead stream by interrupting this thread; clear it so the pause still happens
            Thread.interrupted();
            try {
                Thread.sleep(RECONNECT_DELAY);
            } catch (InterruptedException ex) {
                // close() woke us up; the loop condition decides
            }
        }
    }

    private void readStream() {
        HttpRequest.Builder builder = HttpRequest.newBuilder(streamUri);
        builder.header("Authorization", "Bearer " + apiKey);
        HttpRequest request = builder.build();
        lastLineAt = System.nanoTime();

        try {
            HttpResponse<Stream<String>> response = http.send(request, HttpResponse.BodyHandlers.ofLines());
            try (Stream<String> lines = response.body()) {
                if (response.statusCode() == 401) {
                    stopForRefusedKey();
                    return;
                }
                if (response.statusCode() != 200) {
                    log.warn("Could not open the flag stream: HTTP {}", response.statusCode());
                    return;
                }

                lines.forEach(this::readLine);
            }
            log.warn("Flag stream ended, reconnecting");
        } catch (IOException | UncheckedIOException | JacksonException ex) {
            if (closed) return;
            log.warn("Flag stream failed: {}", ex.toString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private void readLine(String line) {
        lastLineAt = System.nanoTime();
        if (!line.startsWith("data:")) return;

        List<Flag> flags = jsonMapper.readValue(line.substring("data:".length()), new TypeReference<List<Flag>>() {});
        replaceFlags(flags, lastLineAt);
    }

    // A wrong or revoked key stays refused, so asking again every few seconds would only fill the log
    private synchronized void stopForRefusedKey() {
        if (closed) return;

        log.error("The flag server refused the API key (HTTP 401). Flags keep their last values until the app restarts with a valid key");
        close();
    }
}
