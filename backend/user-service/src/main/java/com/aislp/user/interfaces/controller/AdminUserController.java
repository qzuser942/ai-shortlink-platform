package com.aislp.user.interfaces.controller;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.PageResult;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.user.application.service.RbacAdminService;
import com.aislp.user.interfaces.dto.RbacDtos.AdminUserView;
import com.aislp.user.interfaces.dto.RbacDtos.AssignRolesRequest;
import com.aislp.user.interfaces.dto.RbacDtos.UpdateStatusRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final RbacAdminService rbacAdminService;

    @GetMapping
    public Result<PageResult<AdminUserView>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        requireAdmin();
        return Result.ok(rbacAdminService.listUsers(page, size, status, keyword));
    }

    @GetMapping("/{userId}")
    public Result<AdminUserView> get(@PathVariable Long userId) {
        requireAdmin();
        return Result.ok(rbacAdminService.getUser(userId));
    }

    @PutMapping("/{userId}/status")
    public Result<AdminUserView> updateStatus(@PathVariable Long userId,
                                              @Valid @RequestBody UpdateStatusRequest request) {
        requireAdmin();
        return Result.ok(rbacAdminService.updateStatus(UserContext.requireUserId(), userId,
                request.status()));
    }

    @PutMapping("/{userId}/roles")
    public Result<AdminUserView> assignRoles(@PathVariable Long userId,
                                             @RequestBody AssignRolesRequest request) {
        requireAdmin();
        return Result.ok(rbacAdminService.assignRoles(UserContext.requireUserId(), userId,
                request.roleIds()));
    }

    private void requireAdmin() {
        if (!UserContext.hasRole(ROLE_ADMIN)) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
        }
    }
}
