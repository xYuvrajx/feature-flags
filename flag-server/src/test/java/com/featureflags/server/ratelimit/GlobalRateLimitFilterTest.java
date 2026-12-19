package com.featureflags.server.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalRateLimitFilterTest {

    private final List<Exception> resolved = new ArrayList<>();
    private final GlobalRateLimitFilter filter = new GlobalRateLimitFilter(new RateLimiter(() -> 0L), (request, response, handler, ex) -> {
        resolved.add(ex);
        return new ModelAndView();
    });

    @Test
    void passesRequestsOnUntilTheLimitThenHandsTheErrorToTheExceptionHandler() throws Exception {
        for (int i = 0; i < RateLimiter.PER_CLIENT_BURST; i++) assertThat(send("203.0.113.7").getRequest()).isNotNull();

        MockFilterChain refused = send("203.0.113.7");
        assertThat(refused.getRequest()).as("the request never reached the next filter").isNull();
        assertThat(resolved).singleElement().isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void keysOnTheRemoteAddressTomcatResolved() throws Exception {
        for (int i = 0; i <= RateLimiter.PER_CLIENT_BURST; i++) send("203.0.113.7");

        assertThat(send("198.51.100.4").getRequest()).isNotNull();
    }

    private MockFilterChain send(String remoteAddr) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/me");
        request.setRemoteAddr(remoteAddr);
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        return chain;
    }
}
