package com.featureflags.server.ratelimit;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

import java.time.Duration;

// 429 with a Retry-After header, so a client knows how long to wait
public class TooManyRequestsException extends ErrorResponseException {

    public TooManyRequestsException(Duration wait, String detail) {
        super(HttpStatus.TOO_MANY_REQUESTS);
        setDetail(detail);
        getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, wait.toSeconds())));
    }
}
