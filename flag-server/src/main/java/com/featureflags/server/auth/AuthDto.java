package com.featureflags.server.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public final class AuthDto {

    private AuthDto() {} // no required but prevents from instantiation

    // shared by registration and login
    public record AuthRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 72, message = "must be 8 to 72 characters") String password
    ) {
        // before validation: lowercasing can make an address longer
        public AuthRequest {
            if (email != null) email = email.toLowerCase(Locale.ROOT);
        }
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "must be 8 to 72 characters") String newPassword
    ) {
    }

    public record TokenResponse(String token) {
    }

    public record UserResponse(Long id, String email) {
    }
}
