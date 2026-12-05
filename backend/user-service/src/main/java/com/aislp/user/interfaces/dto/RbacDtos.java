package com.aislp.user.interfaces.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class RbacDtos {

    private RbacDtos() {
    }

    public record AdminUserView(Long userId, String username, String email, String nickname,
                                String status, List<String> roles, LocalDateTime createdAt) {
    }

    public record UpdateStatusRequest(@NotBlank String status) {
    }

    public record AssignRolesRequest(List<Long> roleIds) {
    }

    public record RoleView(Long roleId, String roleCode, String roleName, String description,
                           List<Long> permissionIds) {
    }

    public record RoleUpsertRequest(@NotBlank @Size(max = 64) String roleCode,
                                    @NotBlank @Size(max = 64) String roleName,
                                    @Size(max = 255) String description) {
    }

    public record PermissionView(Long permissionId, String permissionCode, String permissionName) {
    }

    public record AssignPermissionsRequest(List<Long> permissionIds) {
    }
}
