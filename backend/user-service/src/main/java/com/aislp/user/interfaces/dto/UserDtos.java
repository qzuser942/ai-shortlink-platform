package com.aislp.user.interfaces.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class UserDtos {

    private UserDtos() {
    }

    public record UpdateProfileRequest(
            @Size(min = 4, max = 32) String username,
            @Email @Size(max = 128) String email,
            @Size(max = 64) String nickname,
            @Size(max = 512) String avatarUrl) {
    }

    public record ChangePasswordRequest(
            @NotBlank String oldPassword,
            @NotBlank @Size(min = 8, max = 64) String newPassword) {
    }

    public record UserStatusResponse(Long userId, String status) {
    }
}
