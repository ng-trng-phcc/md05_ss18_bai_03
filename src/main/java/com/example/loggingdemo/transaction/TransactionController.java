package com.example.loggingdemo.transaction;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
@RestController
public class TransactionController {
    private static final Logger log = LoggerFactory.getLogger(TransactionController.class);
    private final TransactionService service;
    public TransactionController(TransactionService service) { this.service = service; }
    @GetMapping("/api/transactions/verify")
    public ResponseEntity<Map<String,String>> verify(@RequestParam(name="case") String testCase,
                                                     @RequestParam String probeId) throws InterruptedException {
        if ((!testCase.equals("success") && !testCase.equals("failure")) || !probeId.matches("[A-Za-z0-9_-]{1,80}"))
            return ResponseEntity.badRequest().body(Map.of("result", "invalid request"));
        log.info("Transaction started probeId={}", probeId);
        try {
            service.process(probeId, testCase.equals("failure"));
            log.info("Transaction completed probeId={}", probeId);
            return ResponseEntity.ok(Map.of("result", "ok", "probeId", probeId));
        } catch (IllegalStateException e) {
            log.error("Transaction Failed probeId={}", probeId, e);
            return ResponseEntity.internalServerError().body(Map.of("result", "controlled failure", "probeId", probeId));
        }
    }
}
