package com.featureflags.server.auth;

import com.featureflags.server.apikey.ApiKeyFilter;
import com.featureflags.server.apikey.ApiKeyService;
import com.featureflags.server.ratelimit.GlobalRateLimitFilter;
import com.featureflags.server.ratelimit.RateLimiter;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerExceptionResolver;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
public class SecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain sdkFilterChain(HttpSecurity http, ApiKeyService apiKeyService, RateLimiter rateLimiter, @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        http.securityMatcher("/sdk/**");
        http.csrf(AbstractHttpConfigurer::disable);
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        // A stream ends with an internal ASYNC dispatch of the already-checked request; ApiKeyFilter doesn't run on it
        http.authorizeHttpRequests(rules -> rules.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll().anyRequest().authenticated());
        // Ahead of any authentication, so a flood is turned away before the API key lookup reaches Postgres
        http.addFilterAfter(new GlobalRateLimitFilter(rateLimiter, exceptionResolver), HeaderWriterFilter.class);
        http.addFilterBefore(new ApiKeyFilter(apiKeyService), AnonymousAuthenticationFilter.class);
        http.exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized(exceptionResolver, "Missing, invalid or revoked API key")));
        return http.build();
    }

    // Everything outside /sdk/**: the dashboard API, logged in with a JWT
    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(HttpSecurity http, RateLimiter rateLimiter, @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        // The client sends a bearer token in the Authorization header on each protected request.
        http.csrf(AbstractHttpConfigurer::disable);
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.authorizeHttpRequests(rules -> rules.requestMatchers("/api/auth/**").permitAll().anyRequest().authenticated());
        http.addFilterAfter(new GlobalRateLimitFilter(rateLimiter, exceptionResolver), HeaderWriterFilter.class);
        http.oauth2ResourceServer(server -> {
            server.jwt(Customizer.withDefaults());
            server.authenticationEntryPoint(unauthorized(exceptionResolver, "Missing, invalid or expired login token"));
        });
        return http.build();
    }

    // Spring Security sends its 401 before any controller runs, with an empty body.
    // Passing it to GlobalExceptionHandler gives it the same problem JSON as every other error.
    private static AuthenticationEntryPoint unauthorized(HandlerExceptionResolver exceptionResolver, String detail) {
        return (request, response, ex) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            exceptionResolver.resolveException(request, response, null, new ResponseStatusException(HttpStatus.UNAUTHORIZED, detail));
        };
    }

    // One secret both signs tokens (encoder) and checks them (decoder): HMAC-SHA256
    @Bean
    SecretKey jwtKey(@Value("${jwt.secret}") String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return NimbusJwtEncoder.withSecretKey(jwtKey).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtKey) {
        return NimbusJwtDecoder.withSecretKey(jwtKey).build();
    }

    // Hashes passwords with a random salt, slow on purpose to make guessing expensive
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
