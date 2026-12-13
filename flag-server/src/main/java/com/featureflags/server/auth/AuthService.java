package com.featureflags.server.auth;

import com.featureflags.server.auth.AuthDto.AuthRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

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
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        User user = users.save(new User(email, passwordEncoder.encode(request.password()))); // store only the hash
        return jwtService.createToken(user);
    }

    // Same answer for "no such email" and "wrong password", so nobody can probe which emails exist
    public String login(AuthRequest request) {
        String email = request.email().toLowerCase();
        Optional<User> found = users.findByEmail(email);

        boolean validLogin = found.isPresent()
                && passwordEncoder.matches(request.password(), found.get().getPasswordHash());
        if (!validLogin) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password");
        }

        User user = found.get();
        return jwtService.createToken(user);
    }
}
