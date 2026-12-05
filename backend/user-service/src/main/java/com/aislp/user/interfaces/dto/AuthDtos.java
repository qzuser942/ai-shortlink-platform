package com.aislp.user.interfaces.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 4, max = 32) String username,
            @NotBlank @Email @Size(max = 128) String email,
            @NotBlank @Size(min = 8, max = 64) String password) {
    }

    public record LoginRequest(@NotBlank String account, @NotBlank String password) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {
    }

    public record MeResponse(Long userId,
                             String username,
                             String email,
                             String nickname,
                             String avatarUrl,
                             List<String> roles,
                             List<String> permissions) {
    }

    public record TokenValidateRequest(@NotBlank String token) {
    }

    public record TokenValidateResponse(boolean valid, Long userId, List<String> roles) {
    }
}
