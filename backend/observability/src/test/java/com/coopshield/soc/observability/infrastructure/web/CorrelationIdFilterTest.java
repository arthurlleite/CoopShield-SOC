package com.coopshield.soc.observability.infrastructure.web;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void reusesAValidIncomingCorrelationId() throws Exception {
        String incoming = "3f2b8c1e-5d6a-4b7c-9e0f-1a2b3c4d5e6f";
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.HEADER, incoming);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> duringRequest = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> duringRequest.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

        assertThat(duringRequest.get()).isEqualTo(incoming);
        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(incoming);
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void generatesANewIdWhenTheHeaderIsMissing() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, (req, res) -> { });

        assertThat(UUID.fromString(response.getHeader(CorrelationIdFilter.HEADER))).isNotNull();
    }

    @Test
    void neverCopiesAnInvalidHeaderIntoLogsOrResponse() {
        String injected = "abc\n2026-12-14 INFO forged log line";

        String resolved = CorrelationIdFilter.resolve(injected);

        assertThat(resolved).doesNotContain("forged").matches("[0-9a-f-]{36}");
        assertThat(CorrelationIdFilter.resolve("x".repeat(500))).matches("[0-9a-f-]{36}");
    }

    @Test
    void clearsTheMdcEvenWhenTheChainFails() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        try {
            filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
                throw new IllegalStateException("boom");
            });
        } catch (Exception expected) {
            // esperado
        }
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }
}
