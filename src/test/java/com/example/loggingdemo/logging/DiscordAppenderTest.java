package com.example.loggingdemo.logging;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class DiscordAppenderTest {
    private LoggerContext context;
    private HttpServer server;
    private DiscordAppender appender;
    private final AtomicInteger count = new AtomicInteger();
    private final AtomicReference<String> body = new AtomicReference<>();
    private volatile int code = 204;
    private volatile long delay;
    @BeforeEach void setUp() throws Exception {
        context = new LoggerContext(); context.start();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            count.incrementAndGet(); body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try { if (delay > 0) Thread.sleep(delay); exchange.sendResponseHeaders(code, -1); }
            catch (Exception ignored) { } finally { exchange.close(); }
        }); server.start();
    }
    @AfterEach void close() { if (appender != null) appender.stop(); server.stop(0); context.stop(); }
    private void start(int timeout, int capacity) {
        appender = new DiscordAppender(); appender.setContext(context); appender.setName("test");
        appender.setEnabled(true); appender.setTestMode(true); appender.setRequestTimeoutMs(timeout);
        appender.setQueueCapacity(capacity); appender.setWebhookUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/hook"); appender.start();
        assertThat(appender.isStarted()).isTrue();
    }
    private void emit(Level level, String message, String id) {
        var event = new LoggingEvent(); event.setLoggerName("test.actual.logger"); event.setLevel(level);
        event.setMessage(message); event.setTimeStamp(1700000000000L); event.setMDCPropertyMap(id == null ? Map.of() : Map.of("requestId",id));
        appender.doAppend(event);
    }
    private void await(String text) throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime()<end) {
            if (context.getStatusManager().getCopyOfStatusList().stream().anyMatch(s -> s.getMessage().contains(text))) return;
            Thread.sleep(20);
        }
        fail("Missing sanitized status: "+text);
    }
    @Test void onlyErrorIsDeliveredWithUnicodeEscapingAndMdc() throws Exception {
        start(2000,64);
        for (Level level : new Level[]{Level.TRACE,Level.DEBUG,Level.INFO,Level.WARN}) emit(level,"ignore",null);
        Thread.sleep(200); assertThat(count.get()).isZero();
        emit(Level.ERROR,"Lỗi DB \"quote\" \\ newline\n tab\t", "id-one"); await("HTTP 204");
        assertThat(count.get()).isEqualTo(1);
        JsonNode payload=new ObjectMapper().readTree(body.get()); var embed=payload.path("embeds").get(0);
        assertThat(embed.path("color").asInt()).isEqualTo(16711680);
        assertThat(embed.path("description").asText()).isEqualTo("Lỗi DB \"quote\" \\ newline\n tab\t");
        assertThat(embed.path("timestamp").asText()).isEqualTo("2023-11-14T22:13:20Z");
        assertThat(body.get()).contains("id-one", "test.actual.logger", "allowed_mentions");
    }
    @Test void disabledAndInvalidConfigurationDoNotStart() {
        appender=new DiscordAppender(); appender.setContext(context); appender.start(); assertThat(appender.isStarted()).isFalse();
        appender.setEnabled(true); appender.setWebhookUrl("http://example.invalid/secret"); appender.start();
        assertThat(appender.isStarted()).isFalse();
        assertThat(context.getStatusManager().getCopyOfStatusList().toString()).doesNotContain("secret");
    }
    @Test void http500ProducesOneSanitizedFailureAndNoRecursiveRequest() throws Exception {
        code=500; start(2000,64); emit(Level.ERROR,"Lỗi DB",null); await("HTTP 500"); Thread.sleep(300);
        assertThat(count.get()).isEqualTo(1); assertThat(context.getStatusManager().getCopyOfStatusList().toString()).doesNotContain("/hook");
    }
    @Test void rateLimitDoesNotRetry() throws Exception {
        code=429; start(2000,64); emit(Level.ERROR,"Lỗi DB",null); await("429 (rate limited; no retry)"); Thread.sleep(300);
        assertThat(count.get()).isEqualTo(1);
    }
    @Test void timeoutIsBoundedAndDoesNotBlockLoggingThread() throws Exception {
        delay=900; start(200,64); long begin=System.nanoTime(); emit(Level.ERROR,"Lỗi DB",null);
        assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-begin)).isLessThan(500);
        await("failed: timeout"); assertThat(count.get()).isEqualTo(1);
    }
    @Test void boundedQueueRejectsOverflowAndStops() throws Exception {
        delay=1000; start(250,1); emit(Level.ERROR,"one",null);
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(3); while(count.get()==0 && System.nanoTime()<end) Thread.sleep(10);
        assertThat(count.get()).isEqualTo(1); emit(Level.ERROR,"two",null); emit(Level.ERROR,"three",null);
        await("queue full"); long begin=System.nanoTime(); appender.stop();
        assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-begin)).isLessThan(6500);
        assertThat(appender.isStarted()).isFalse();
    }
    @Test void demoGuardOnlyAllowsTheDedicatedControllerLogger() throws Exception {
        appender = new DiscordAppender(); appender.setContext(context); appender.setName("demo-test");
        appender.setEnabled(true); appender.setTestMode(true); appender.setDemoLoggerOnly(true);
        appender.setWebhookUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/hook"); appender.start();
        emit(Level.ERROR,"unrelated",null); Thread.sleep(150); assertThat(count.get()).isZero();
        var event = new LoggingEvent(); event.setLoggerName("com.example.loggingdemo.controller.NotificationTestController");
        event.setLevel(Level.ERROR); event.setMessage("Lỗi DB"); event.setTimeStamp(1700000000000L); event.setMDCPropertyMap(Map.of());
        appender.doAppend(event); await("HTTP 204"); assertThat(count.get()).isEqualTo(1);
        assertThat(body.get()).doesNotContain("Request ID");
    }
    @Test void longMessagesAreBounded() throws Exception {
        start(2000,64); emit(Level.ERROR,"é".repeat(1500),null); await("HTTP 204");
        assertThat(new ObjectMapper().readTree(body.get()).path("embeds").get(0).path("description").asText()).hasSize(1000);
    }
}
