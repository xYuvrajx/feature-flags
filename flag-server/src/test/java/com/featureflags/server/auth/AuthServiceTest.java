package com.featureflags.server.auth;

import com.featureflags.server.auth.AuthDto.AuthRequest;
import com.featureflags.server.auth.AuthDto.ChangePasswordRequest;
import com.featureflags.server.ratelimit.TooManyRequestsException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = spy(new BCryptPasswordEncoder(4)); // low cost keeps the test fast
    private final JwtService jwtService = mock(JwtService.class);
    private final AuthService auth = new AuthService(users, encoder, jwtService, new LoginLimiter());

    @Test
    void unknownEmailStillHashed() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> auth.login(new AuthRequest("nobody@example.com", "some-password")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(encoder).matches(eq("some-password"), anyString());
    }

    @Test
    void unknownEmailLockedToo() {
        when(users.findByEmail(anyString())).thenReturn(Optional.empty());
        AuthRequest request = new AuthRequest("nobody@example.com", "some-password");

        for (int i = 0; i < LoginLimiter.MAX_FAILURES; i++) {
            assertThatThrownBy(() -> auth.login(request)).hasMessageContaining("Wrong email or password");
        }
        assertThatThrownBy(() -> auth.login(request)).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void rightPasswordLogsIn() {
        User bob = new User("bob@example.com", encoder.encode("right-password"));
        when(users.findByEmail("bob@example.com")).thenReturn(Optional.of(bob));
        when(jwtService.createToken(bob)).thenReturn("token");

        assertThat(auth.login(new AuthRequest("Bob@example.com", "right-password"))).isEqualTo("token");
    }

    @Test
    void wrongCurrentPasswordLockedToo() {
        User bob = new User("bob@example.com", encoder.encode("right-password"));
        when(users.findById(1L)).thenReturn(Optional.of(bob));
        ChangePasswordRequest request = new ChangePasswordRequest("wrong-password", "new-password");

        for (int i = 0; i < LoginLimiter.MAX_FAILURES; i++) {
            assertThatThrownBy(() -> auth.changePassword(1L, request)).hasMessageContaining("Current password is wrong");
        }
        assertThatThrownBy(() -> auth.changePassword(1L, request)).isInstanceOf(TooManyRequestsException.class);
    }

    // İ becomes two characters in lower case
    @Test
    void lengthCheckedInLowerCase() {
        AuthRequest request = new AuthRequest("İ".repeat(64) + "@" + ("İ".repeat(20) + ".").repeat(4) + "com", "some-password");

        assertThat(request.email()).hasSizeGreaterThan(255);
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request)).isNotEmpty();
        }
    }

    @Test
    void demoAddressCannotSignUp() {
        assertThatThrownBy(() -> auth.register(new AuthRequest("Me@Demo.invalid", "some-password")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
