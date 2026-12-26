package com.example.loggingdemo.controller;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/logs")
public class LoggingDemoController {
    private static final Logger log = LoggerFactory.getLogger(LoggingDemoController.class);

    @GetMapping("/info")
    public ResponseEntity<Map<String, String>> info() {
        log.info("JSON_INFO_PROBE: normal request processed");
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    @GetMapping("/exception")
    public ResponseEntity<Map<String, String>> exception() {
        try {
            throw new IllegalStateException("JSON_EXCEPTION_PROBE: intentional demonstration error",
                    new IllegalArgumentException("JSON_CAUSE_PROBE: nested exception"));
        } catch (IllegalStateException exception) {
            log.error("JSON_EXCEPTION_PROBE: controlled exception occurred", exception);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "status", "error", "message", "Intentional logging demonstration"));
        }
    }
}
