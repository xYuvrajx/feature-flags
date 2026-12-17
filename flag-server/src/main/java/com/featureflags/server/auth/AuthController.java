package com.featureflags.server.auth;

import com.featureflags.server.auth.AuthDto.AuthRequest;
import com.featureflags.server.auth.AuthDto.ChangePasswordRequest;
import com.featureflags.server.auth.AuthDto.TokenResponse;
import com.featureflags.server.auth.AuthDto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // @Valid runs the checks in AuthRequest before this method is called
    @PostMapping("/auth/register")
    ResponseEntity<TokenResponse> register(@Valid @RequestBody AuthRequest request) {
        TokenResponse response = new TokenResponse(authService.register(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/auth/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody AuthRequest request) {
        TokenResponse response = new TokenResponse(authService.login(request));
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    // Needs a token: shows who it belongs to (Spring has already checked it)
    @GetMapping("/me")
    ResponseEntity<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        UserResponse response = new UserResponse(Long.valueOf(jwt.getSubject()), jwt.getClaimAsString("email"));
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PutMapping("/me/password")
    ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(Long.valueOf(jwt.getSubject()), request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
