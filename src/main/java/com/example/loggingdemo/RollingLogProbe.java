package com.example.loggingdemo;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.status.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="demo.rotation.enabled", havingValue="true")
public class RollingLogProbe implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(RollingLogProbe.class);
    private final Environment environment;
    public RollingLogProbe(Environment environment) { this.environment = environment; }

    @Override public void run(ApplicationArguments args) {
        int events = environment.getProperty("demo.rotation.events", Integer.class, 30000);
        int size = environment.getProperty("demo.rotation.payload-size", Integer.class, 1024);
        if (events < 1 || size < 1 || events > 35000 || size > 1024 || (long) events * (size + 256) > 40L * 1024 * 1024) {
            throw new IllegalArgumentException("Verification workload exceeds bounded limits");
        }
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        var root = context.getLogger(Logger.ROOT_LOGGER_NAME);
        var appender = root.getAppender("FILE");
        if (!(appender instanceof RollingFileAppender<?> file) || !file.isStarted()
            || !(file.getRollingPolicy() instanceof SizeAndTimeBasedRollingPolicy<?> policy) || !policy.isStarted()) {
            throw new IllegalStateException("Rolling file policy not active");
        }
        long errors = context.getStatusManager().getCopyOfStatusList().stream().filter(s -> s.getEffectiveLevel() >= Status.ERROR).count();
        if (errors != 0) throw new IllegalStateException("Logback initialization errors: " + errors);
        log.info("{}", String.format("RUNTIME appender=%s policy=%s pattern=%s maxHistory=%d cleanupOnStart=%s root=%s com.example=%s statusErrors=%d%n",
            file.getClass().getSimpleName(), policy.getClass().getSimpleName(), policy.getFileNamePattern(), policy.getMaxHistory(), policy.isCleanHistoryOnStart(),
            root.getEffectiveLevel(), context.getLogger("com.example").getEffectiveLevel(), errors));
        context.getStatusManager().getCopyOfStatusList().stream().map(Status::getMessage)
            .filter(message -> message.contains("Archive files will be limited"))
            .forEach(message -> log.info("LOGBACK_STATUS {}", message));
        log.info("WORKLOAD starting events={} payload-size={}", events, size);
        String payload = "X".repeat(size);
        for (int i = 1; i <= events; i++) log.info("ROTATION_EVENT id={} payload={}", i, payload);
        log.info("WORKLOAD complete events={}", events);
    }
}
