package com.example.loggingdemo.control;
import com.storex.payment.PaymentLoggingService;
import java.lang.management.ManagementFactory;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
@RestController
public class VerificationController {
    private static final Logger log = LoggerFactory.getLogger(VerificationController.class);
    private final String instanceId = UUID.randomUUID().toString();
    private final PaymentLoggingService service;
    public VerificationController(PaymentLoggingService service) { this.service = service; }
    @GetMapping("/api/payment/log-probe")
    public Map<String,String> probe(@RequestParam String probeId) {
        if (!probeId.matches("[A-Za-z0-9_-]{1,80}")) throw new IllegalArgumentException("invalid probeId");
        service.verifyLogging(probeId);
        log.debug("CONTROL_DEBUG_PROBE probeId={}", probeId);
        log.info("CONTROL_INFO_PROBE probeId={}", probeId);
        return Map.of("probeId", probeId, "result", "ok");
    }
    @GetMapping("/api/verification/instance")
    public Map<String,Object> instance() {
        return Map.of("pid", ProcessHandle.current().pid(), "jvmStartTime", ManagementFactory.getRuntimeMXBean().getStartTime(), "instanceId", instanceId);
    }
}
