package com.aislp.user.interfaces.controller;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.user.application.service.RbacAdminService;
import com.aislp.user.interfaces.dto.RbacDtos.AssignPermissionsRequest;
import com.aislp.user.interfaces.dto.RbacDtos.PermissionView;
import com.aislp.user.interfaces.dto.RbacDtos.RoleUpsertRequest;
import com.aislp.user.interfaces.dto.RbacDtos.RoleView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 角色与权限维护（API 5.4），要求 ROLE_ADMIN。
 */
@RestController
@RequiredArgsConstructor
public class RbacAdminController {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final RbacAdminService rbacAdminService;

    @GetMapping("/roles")
    public Result<List<RoleView>> listRoles() {
        requireAdmin();
        return Result.ok(rbacAdminService.listRoles());
    }

    @PostMapping("/roles")
    public ResponseEntity<Result<RoleView>> createRole(@Valid @RequestBody RoleUpsertRequest request) {
        requireAdmin();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Result.ok(rbacAdminService.createRole(request)));
    }

    @PutMapping("/roles/{roleId}")
    public Result<RoleView> updateRole(@PathVariable Long roleId,
                                       @Valid @RequestBody RoleUpsertRequest request) {
        requireAdmin();
        return Result.ok(rbacAdminService.updateRole(roleId, request));
    }

    @DeleteMapping("/roles/{roleId}")
    public Result<Map<String, Boolean>> deleteRole(@PathVariable Long roleId) {
        requireAdmin();
        rbacAdminService.deleteRole(roleId);
        return Result.ok(Map.of("deleted", true));
    }

    @GetMapping("/permissions")
    public Result<List<PermissionView>> listPermissions() {
        requireAdmin();
        return Result.ok(rbacAdminService.listPermissions());
    }

    @PostMapping("/roles/{roleId}/permissions")
    public Result<RoleView> assignPermissions(@PathVariable Long roleId,
                                              @RequestBody AssignPermissionsRequest request) {
        requireAdmin();
        return Result.ok(rbacAdminService.assignPermissions(roleId, request.permissionIds()));
    }

    private void requireAdmin() {
        if (!UserContext.hasRole(ROLE_ADMIN)) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
        }
    }
}
