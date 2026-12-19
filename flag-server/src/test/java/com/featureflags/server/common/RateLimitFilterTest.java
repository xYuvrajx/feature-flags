package com.featureflags.server.common;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private long now = 1_000_000_000L;
    private final RateLimitFilter filter = new RateLimitFilter(() -> now);

    @Test
    void letsABurstThroughThenAnswers429() throws Exception {
        for (int i = 0; i < RateLimitFilter.PER_CLIENT_BURST; i++) assertThat(send("203.0.113.7", null).getStatus()).isEqualTo(200);

        MockHttpServletResponse refused = send("203.0.113.7", null);
        assertThat(refused.getStatus()).isEqualTo(429);
        assertThat(refused.getHeader("Retry-After")).isEqualTo("1");
        assertThat(refused.getContentType()).isEqualTo("application/problem+json");
        assertThat(refused.getContentAsString()).contains("Too many requests");
    }

    @Test
    void refillsAtTheSteadyRate() throws Exception {
        for (int i = 0; i < RateLimitFilter.PER_CLIENT_BURST; i++) send("203.0.113.7", null);
        now += Duration.ofSeconds(1).toNanos();

        for (int i = 0; i < RateLimitFilter.PER_CLIENT_PER_SECOND; i++) assertThat(send("203.0.113.7", null).getStatus()).isEqualTo(200);
        assertThat(send("203.0.113.7", null).getStatus()).isEqualTo(429);
    }

    @Test
    void otherClientsAreNotSlowedDown() throws Exception {
        for (int i = 0; i <= RateLimitFilter.PER_CLIENT_BURST; i++) send("203.0.113.7", null);

        assertThat(send("198.51.100.4", null).getStatus()).isEqualTo(200);
    }

    @Test
    void usesTheForwardedIpOnlyWhenTheRequestCameThroughCaddy() throws Exception {
        for (int i = 0; i <= RateLimitFilter.PER_CLIENT_BURST; i++) send("127.0.0.1", "203.0.113.7");
        assertThat(send("127.0.0.1", "203.0.113.7").getStatus()).isEqualTo(429);

        // someone connecting directly can't pretend to be another client
        assertThat(send("198.51.100.4", "203.0.113.7").getStatus()).isEqualTo(200);
        assertThat(RateLimitFilter.clientIp(request("198.51.100.4", "203.0.113.7"))).isEqualTo("198.51.100.4");
    }

    @Test
    void capsTheWholeServer() throws Exception {
        for (int i = 0; i < RateLimitFilter.SERVER_BURST; i++) assertThat(send("10.0." + (i / 250) + "." + (i % 250), null).getStatus()).isEqualTo(200);

        assertThat(send("198.51.100.4", null).getStatus()).isEqualTo(429);
    }

    private MockHttpServletResponse send(String remoteAddr, String forwardedFor) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request(remoteAddr, forwardedFor), response, new MockFilterChain());
        return response;
    }

    private static MockHttpServletRequest request(String remoteAddr, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/me");
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) request.addHeader("X-Forwarded-For", forwardedFor);
        return request;
    }
}
