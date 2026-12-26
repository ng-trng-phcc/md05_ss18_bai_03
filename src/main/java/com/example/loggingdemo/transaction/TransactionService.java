package com.example.loggingdemo.transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
@Service
public class TransactionService {
    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);
    public void process(String probeId, boolean failure) throws InterruptedException {
        log.info("Order validated probeId={}", probeId);
        Thread.sleep(100);
        if (failure) throw new IllegalStateException("Synthetic transaction failure");
        log.info("Payment processed probeId={}", probeId);
    }
}
