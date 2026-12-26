package com.example.loggingdemo.controller;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/notifications/test")
public class NotificationTestController {
    private static final Logger log = LoggerFactory.getLogger(NotificationTestController.class);
    @PostMapping("/levels") public Map<String,String> levels() {
        log.trace("NOTIFY_TRACE_PROBE"); log.debug("NOTIFY_DEBUG_PROBE");
        log.info("NOTIFY_INFO_PROBE"); log.warn("NOTIFY_WARN_PROBE");
        return Map.of("status", "lower-level-events-generated");
    }
    @PostMapping("/error") public Map<String,String> error() {
        log.error("Lỗi DB"); return Map.of("status", "error-event-generated");
    }
    @PostMapping("/escape") public Map<String,String> escape() {
        log.error("Lỗi DB: \"kiểm tra\" \\ đường dẫn\n dòng mới\t tab");
        return Map.of("status", "escaped-error-generated");
    }
    @PostMapping("/exception") public ResponseEntity<Map<String,String>> exception() {
        try { throw new IllegalStateException("Controlled database failure for webhook testing"); }
        catch (IllegalStateException e) {
            log.error("Lỗi DB", e);
            return ResponseEntity.internalServerError().body(Map.of("status", "controlled-error"));
        }
    }
}
