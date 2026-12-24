package com.featureflags.server.auth;

import com.featureflags.server.auth.AuthDto.AuthRequest;
import com.featureflags.server.auth.AuthDto.ChangePasswordRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginLimiter loginLimiter;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService, LoginLimiter loginLimiter) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginLimiter = loginLimiter;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    public String register(AuthRequest request) {
        String email = request.email().toLowerCase();
        if (email.endsWith(User.DEMO_EMAIL_DOMAIN)) throw fieldError("email", "Addresses ending in @demo.invalid are kept for the demo");
        if (tooLongForBcrypt(request.password())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long: at most 72 bytes, and letters outside English take 2 to 4 bytes each");
        loginLimiter.checkSignUp();

        try {
            User user = users.save(new User(email, passwordEncoder.encode(request.password())));
            return jwtService.createToken(user);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cause
                    && User.UNIQUE_EMAIL.equals(cause.getConstraintName())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
            }
            throw ex;
        }
    }

    // same reply and timing whether or not the email exists
    public String login(AuthRequest request) {
        String email = request.email().toLowerCase();
        loginLimiter.checkLogin(email);
        Optional<User> found = users.findByEmail(email);

        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = !tooLongForBcrypt(request.password()) && passwordEncoder.matches(request.password(), hash);
        if (found.isEmpty() || !passwordMatches) {
            loginLimiter.loginFailed(email);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password");
        }

        loginLimiter.loginSucceeded(email);
        return jwtService.createToken(found.get());
    }

    // wrong current password is a 400, not 401: a 401 logs the dashboard out
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = users.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account no longer exists"));
        loginLimiter.checkLogin(user.getEmail());

        boolean currentMatches = !tooLongForBcrypt(request.currentPassword()) && passwordEncoder.matches(request.currentPassword(), user.getPasswordHash());
        if (!currentMatches) {
            loginLimiter.loginFailed(user.getEmail());
            throw fieldError("currentPassword", "Current password is wrong");
        }

        loginLimiter.loginSucceeded(user.getEmail());
        if (tooLongForBcrypt(request.newPassword())) throw fieldError("newPassword", "Too long: at most 72 bytes, and letters outside English take 2 to 4 bytes each");

        user.changePassword(passwordEncoder.encode(request.newPassword()));
        users.save(user);
    }

    // same "errors" shape as a failed @Valid
    private ResponseStatusException fieldError(String field, String message) {
        ResponseStatusException ex = new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        ex.getBody().setProperty("errors", Map.of(field, message));
        return ex;
    }

    // BCrypt takes 72 bytes, @Size counts characters
    private boolean tooLongForBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }
}
