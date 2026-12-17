package com.featureflags.server.auth;

import com.featureflags.server.auth.AuthDto.AuthRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // Creates the account and logs the user in right away
    public String register(AuthRequest request) {
        String email = request.email().toLowerCase(); // Bob@x.com and bob@x.com are the same account
        if (tooLongForBcrypt(request.password())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long: at most 72 bytes, and letters outside English take 2 to 4 bytes each");

        try {
            User user = users.save(new User(email, passwordEncoder.encode(request.password()))); // store only the hash
            return jwtService.createToken(user);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cause
                    && User.UNIQUE_EMAIL.equals(cause.getConstraintName())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
            }
            throw ex;
        }
    }

    // Same answer for "no such email" and "wrong password", so nobody can probe which emails exist
    public String login(AuthRequest request) {
        String email = request.email().toLowerCase();
        Optional<User> found = users.findByEmail(email);

        boolean validLogin = found.isPresent() && !tooLongForBcrypt(request.password()) && passwordEncoder.matches(request.password(), found.get().getPasswordHash());
        if (!validLogin) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password");

        User user = found.get();
        return jwtService.createToken(user);
    }

    // BCrypt can't take more than 72 bytes, and @Size(max = 72) counts characters, not bytes
    private boolean tooLongForBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }
}
