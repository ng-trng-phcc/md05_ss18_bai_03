package com.storex.payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
@Service
public class PaymentLoggingService {
    private static final Logger log = LoggerFactory.getLogger(PaymentLoggingService.class);
    public void verifyLogging(String probeId) {
        log.trace("PAYMENT_TRACE_PROBE probeId={}", probeId);
        log.debug("PAYMENT_DEBUG_PROBE probeId={}", probeId);
        log.info("PAYMENT_INFO_PROBE probeId={}", probeId);
    }
}
