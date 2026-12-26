package com.example.loggingdemo.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Educational best-effort notification appender; never logs through SLF4J. */
public class DiscordAppender extends AppenderBase<ILoggingEvent> {
    private static final ObjectMapper JSON = new ObjectMapper();
    private boolean enabled;
    private boolean testMode;
    private boolean demoLoggerOnly;
    private String webhookUrl = "";
    private int connectTimeoutMs = 3000;
    private int requestTimeoutMs = 5000;
    private int queueCapacity = 64;
    private URI endpoint;
    private HttpClient client;
    private ThreadPoolExecutor worker;
    public void setEnabled(boolean value) { enabled = value; }
    public void setTestMode(boolean value) { testMode = value; }
    public void setDemoLoggerOnly(boolean value) { demoLoggerOnly = value; }
    public void setWebhookUrl(String value) { webhookUrl = value == null ? "" : value; }
    public void setConnectTimeoutMs(int value) { connectTimeoutMs = value; }
    public void setRequestTimeoutMs(int value) { requestTimeoutMs = value; }
    public void setQueueCapacity(int value) { queueCapacity = value; }

    @Override public void start() {
        if (!enabled) { addInfo("Discord notifications disabled"); return; }
        try {
            String configuredUrl = webhookUrl.isBlank() ? System.getenv("DISCORD_WEBHOOK_URL") : webhookUrl;
            if (configuredUrl == null) throw new IllegalArgumentException("missing configuration");
            URI uri = URI.create(configuredUrl);
            boolean validTest = testMode && "http".equalsIgnoreCase(uri.getScheme())
                && ("127.0.0.1".equals(uri.getHost()) || "[::1]".equals(uri.getHost()));
            boolean validDiscord = !testMode && "https".equalsIgnoreCase(uri.getScheme())
                && ("discord.com".equalsIgnoreCase(uri.getHost()) || "discordapp.com".equalsIgnoreCase(uri.getHost()))
                && uri.getPath() != null && uri.getPath().startsWith("/api/webhooks/");
            if ((!validTest && !validDiscord) || uri.getUserInfo() != null || uri.getFragment() != null
                    || connectTimeoutMs < 1 || connectTimeoutMs > 30000 || requestTimeoutMs < 1
                    || requestTimeoutMs > 30000 || queueCapacity < 1 || queueCapacity > 1024)
                throw new IllegalArgumentException("invalid configuration");
            endpoint = uri;
            client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(connectTimeoutMs))
                    .followRedirects(HttpClient.Redirect.NEVER).build();
            worker = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), task -> {
                    Thread thread = new Thread(task, "discord-webhook-worker");
                    thread.setDaemon(true);
                    return thread;
                }, new ThreadPoolExecutor.AbortPolicy());
            super.start();
            addInfo("Discord notifications enabled");
        } catch (RuntimeException e) {
            addWarn("Discord notification configuration invalid; delivery disabled");
        }
    }

    private record Notification(String message, String logger, String timestamp, String requestId) { }
    private static String limit(String value, int maxCodePoints) {
        if (value == null || value.isBlank()) return "(empty)";
        return value.codePointCount(0, value.length()) <= maxCodePoints ? value
            : value.substring(0, value.offsetByCodePoints(0, maxCodePoints));
    }
    private static Map<String,Object> payload(Notification n) {
        List<Map<String,Object>> fields = new ArrayList<>();
        fields.add(Map.of("name", "Environment", "value", "production (educational fixture)", "inline", true));
        fields.add(Map.of("name", "Level", "value", "ERROR", "inline", true));
        fields.add(Map.of("name", "Logger", "value", limit(n.logger(), 256)));
        if (n.requestId() != null && !n.requestId().isBlank())
            fields.add(Map.of("name", "Request ID", "value", limit(n.requestId(), 128)));
        return Map.of("username", "StoreX Error Monitor", "allowed_mentions", Map.of("parse", List.of()),
            "embeds", List.of(Map.of("title", "ERROR — order-service", "description", limit(n.message(), 1000),
                "color", 16711680, "fields", fields, "timestamp", n.timestamp())));
    }
    @Override protected void append(ILoggingEvent event) {
        if (!Level.ERROR.equals(event.getLevel())) return;
        if (demoLoggerOnly && !"com.example.loggingdemo.controller.NotificationTestController".equals(event.getLoggerName())) return;
        try {
            event.prepareForDeferredProcessing();
            Notification data = new Notification(event.getFormattedMessage(), event.getLoggerName(),
                Instant.ofEpochMilli(event.getTimeStamp()).toString(), event.getMDCPropertyMap().get("requestId"));
            worker.execute(() -> deliver(data));
        } catch (RejectedExecutionException e) {
            addWarn("Discord notification dropped: queue full or shutting down");
        } catch (RuntimeException e) {
            addWarn("Discord notification dropped: event capture failed");
        }
    }
    private void deliver(Notification data) {
        try {
            String body = JSON.writeValueAsString(payload(data));
            HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofMillis(requestTimeoutMs))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
            int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status >= 200 && status < 300) addInfo("Discord delivery accepted: HTTP " + status);
            else addWarn("Discord delivery failed: HTTP " + status + (status == 429 ? " (rate limited; no retry)" : ""));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            addWarn("Discord delivery interrupted");
        } catch (Exception e) {
            addWarn(e instanceof java.net.http.HttpTimeoutException
                ? "Discord delivery failed: timeout" : "Discord delivery failed: transport or serialization");
        }
    }
    @Override public void stop() {
        if (!isStarted()) return;
        super.stop();
        worker.shutdown();
        try {
            if (!worker.awaitTermination(6, TimeUnit.SECONDS)) {
                int dropped = worker.shutdownNow().size();
                addWarn("Discord shutdown dropped queued notifications: " + dropped);
                client.shutdownNow();
            } else client.close();
        } catch (InterruptedException e) {
            int dropped = worker.shutdownNow().size();
            client.shutdownNow();
            Thread.currentThread().interrupt();
            addWarn("Discord shutdown interrupted; dropped queued notifications: " + dropped);
        }
    }
}
