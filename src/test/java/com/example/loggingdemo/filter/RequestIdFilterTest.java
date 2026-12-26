package com.example.loggingdemo.filter;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.assertj.core.api.Assertions.*;
class RequestIdFilterTest {
    private final RequestIdFilter filter = new RequestIdFilter();
    @AfterEach void clean() { MDC.clear(); }
    @Test void contextVisibleDownstreamAndRemovedAfterNormalCompletion() throws Exception {
        var response = new MockHttpServletResponse();
        MDC.put("unrelated", "keep");
        filter.doFilter(new MockHttpServletRequest(), response, (request, reply) -> {
            String id = MDC.get("requestId");
            assertThat(UUID.fromString(id).toString()).isEqualTo(id);
            assertThat(response.getHeader("X-Request-ID")).isEqualTo(id);
            Runnable downstream = () -> assertThat(MDC.get("requestId")).isEqualTo(id);
            downstream.run();
            assertThat(MDC.get("unrelated")).isEqualTo("keep");
        });
        assertThat(MDC.get("requestId")).isNull();
        assertThat(MDC.get("unrelated")).isEqualTo("keep");
    }
    @Test void removesContextWhenChainThrows() {
        MDC.put("unrelated", "keep");
        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), (request, response) -> {
            assertThat(MDC.get("requestId")).isNotNull();
            throw new ServletException("controlled");
        })).isInstanceOf(ServletException.class);
        assertThat(MDC.get("requestId")).isNull();
        assertThat(MDC.get("unrelated")).isEqualTo("keep");
    }
    @Test void restoresPreviousValueEvenOnException() {
        MDC.put("requestId", "prior-context");
        MDC.put("unrelated", "keep");
        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), (request, response) -> {
            assertThat(MDC.get("requestId")).isNotEqualTo("prior-context");
            throw new ServletException("controlled");
        })).isInstanceOf(ServletException.class);
        assertThat(MDC.get("requestId")).isEqualTo("prior-context");
        assertThat(MDC.get("unrelated")).isEqualTo("keep");
    }
    @Test void sequentialRequestsOnSameThreadNeverInheritContext() throws Exception {
        AtomicReference<String> first = new AtomicReference<>();
        long threadId = Thread.currentThread().threadId();
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), (request, response) -> {
            assertThat(Thread.currentThread().threadId()).isEqualTo(threadId);
            first.set(MDC.get("requestId"));
        });
        assertThat(MDC.get("requestId")).isNull();
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), (request, response) -> {
            assertThat(Thread.currentThread().threadId()).isEqualTo(threadId);
            assertThat(MDC.get("requestId")).isNotEqualTo(first.get());
        });
        assertThat(MDC.get("requestId")).isNull();
    }
}
