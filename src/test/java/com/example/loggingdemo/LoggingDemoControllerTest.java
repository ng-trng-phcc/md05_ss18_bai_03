package com.example.loggingdemo;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"server.address=127.0.0.1", "demo.rotation.log-dir=target/test-logs", "spring.profiles.active=prod", "management.server.port=0"})
class LoggingDemoControllerTest {
    @Autowired private TestRestTemplate client;
    @Test void infoExceptionAndRecovery() {
        var before = client.getForEntity("/api/logs/info", String.class);
        var failure = client.getForEntity("/api/logs/exception", String.class);
        var after = client.getForEntity("/api/logs/info", String.class);
        assertThat(before.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(failure.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(failure.getBody()).contains("Intentional logging demonstration").doesNotContain("IllegalStateException", "stack_trace", "JSON_CAUSE_PROBE");
        assertThat(after.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
