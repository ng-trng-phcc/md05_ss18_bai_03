package com.example.loggingdemo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import ch.qos.logback.classic.LoggerContext;
@Component
@ConditionalOnProperty(name="demo.startup-probe.enabled", havingValue="true", matchIfMissing=true)
public class LoggingProbe implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(LoggingProbe.class);
    private static final Logger external = LoggerFactory.getLogger("verification.external");
    public void run(ApplicationArguments args) {
        LoggerContext ctx = (LoggerContext) LoggerFactory.getILoggerFactory();
        log.info("EFFECTIVE root={} com.example={} verification.external={}", ctx.getLogger("ROOT").getEffectiveLevel(), ctx.getLogger("com.example").getEffectiveLevel(), ctx.getLogger("verification.external").getEffectiveLevel());
        log.trace("PROFILE_PROBE TRACE"); log.debug("PROFILE_PROBE DEBUG"); log.info("PROFILE_PROBE INFO"); log.warn("PROFILE_PROBE WARN"); log.error("PROFILE_PROBE ERROR");
        external.trace("ROOT_PROBE TRACE"); external.debug("ROOT_PROBE DEBUG"); external.info("ROOT_PROBE INFO"); external.warn("ROOT_PROBE WARN"); external.error("ROOT_PROBE ERROR");
    }
}
