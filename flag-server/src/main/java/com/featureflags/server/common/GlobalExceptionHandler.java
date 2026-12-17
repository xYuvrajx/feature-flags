package com.featureflags.server.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

// Turns every error from a controller into the same JSON shape (RFC 9457 "problem details"):
// {"status": 409, "title": "Conflict", "detail": "Email is already registered", ...}
// The parent class already does this for Spring's own errors (bad JSON, 404, ResponseStatusException...).
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // Postgres can't store a NUL character (U+0000): 22021 is its error for text, 22P05 for jsonb
    private static final Set<String> NUL_CHARACTER = Set.of("22021", "22P05");

    // @Valid failed: also say which fields and why, e.g. "errors": {"email": "must be a well-formed email address"}
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> {
            // A blank value also breaks @Size or @Pattern, and their order is random: keep "must not be blank"
            boolean blank = "NotBlank".equals(e.getCode());
            if (blank || !errors.containsKey(e.getField())) errors.put(e.getField(), e.getDefaultMessage());
        });
        ex.getBody().setProperty("errors", errors);
        return super.handleMethodArgumentNotValid(ex, headers, status, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        boolean nulCharacter = ex.getMostSpecificCause() instanceof SQLException sql && NUL_CHARACTER.contains(sql.getSQLState());
        if (nulCharacter) return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Text can't contain the NUL character (\\u0000)");

        return handleUnexpected(ex);
    }

    // Anything unexpected: log the details for us, send only a short message to the caller
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");
    }
}
