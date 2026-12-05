package com.aislp.user.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.PageResult;
import com.aislp.user.infrastructure.persistence.entity.SysPermission;
import com.aislp.user.infrastructure.persistence.entity.SysRefreshToken;
import com.aislp.user.infrastructure.persistence.entity.SysRole;
import com.aislp.user.infrastructure.persistence.entity.SysRolePermission;
import com.aislp.user.infrastructure.persistence.entity.SysUser;
import com.aislp.user.infrastructure.persistence.entity.SysUserRole;
import com.aislp.user.infrastructure.persistence.mapper.SysPermissionMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysRefreshTokenMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysRoleMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysRolePermissionMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysUserMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysUserRoleMapper;
import com.aislp.user.interfaces.dto.RbacDtos.AdminUserView;
import com.aislp.user.interfaces.dto.RbacDtos.PermissionView;
import com.aislp.user.interfaces.dto.RbacDtos.RoleUpsertRequest;
import com.aislp.user.interfaces.dto.RbacDtos.RoleView;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Set;

/**
 * RBAC 管理端（API 5.3 / 5.4）：用户状态、角色分配、角色与权限维护。
 */
@Service
@RequiredArgsConstructor
public class RbacAdminService {

    private static final Set<String> ALLOWED_STATUS = Set.of("NORMAL", "DISABLED");
    private static final Set<String> BUILT_IN_ROLES = Set.of("ROLE_USER", "ROLE_ADMIN");

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysRefreshTokenMapper refreshTokenMapper;
    private final AuditLogService auditLogService;

    public PageResult<AdminUserView> listUsers(int page, int size, String status, String keyword) {
        int safeSize = Math.min(size, 100);
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(StringUtils.hasText(status), SysUser::getStatus, status)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(SysUser::getUsername, keyword)
                        .or().like(SysUser::getEmail, keyword))
                .orderByDesc(SysUser::getId);
        Page<SysUser> result = userMapper.selectPage(new Page<>(page, safeSize), wrapper);
        List<AdminUserView> records = result.getRecords().stream().map(this::toView).toList();
        return PageResult.of(records, page, safeSize, result.getTotal());
    }

    public AdminUserView getUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在");
        }
        return toView(user);
    }

    @Transactional
    public AdminUserView updateStatus(Long adminId, Long userId, String status) {
        if (!ALLOWED_STATUS.contains(status)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "状态只能是 NORMAL 或 DISABLED");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在");
        }
        user.setStatus(status);
        userMapper.updateById(user);
        if ("DISABLED".equals(status)) {
            refreshTokenMapper.update(null, new LambdaUpdateWrapper<SysRefreshToken>()
                    .eq(SysRefreshToken::getUserId, userId)
                    .set(SysRefreshToken::getRevoked, 1));
        }
        auditLogService.record(adminId, "USER_STATUS_CHANGE", true,
                java.util.Map.of("targetUserId", userId, "status", status));
        return toView(user);
    }

    @Transactional
    public AdminUserView assignRoles(Long adminId, Long userId, List<Long> roleIds) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在");
        }
        List<Long> safeRoleIds = roleIds == null ? List.of() : roleIds;
        for (Long roleId : safeRoleIds) {
            if (roleMapper.selectById(roleId) == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "角色不存在：" + roleId);
            }
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        for (Long roleId : safeRoleIds) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(userId);
            relation.setRoleId(roleId);
            userRoleMapper.insert(relation);
        }
        auditLogService.record(adminId, "USER_ROLE_ASSIGN", true,
                java.util.Map.of("targetUserId", userId, "roleIds", safeRoleIds));
        return toView(user);
    }

    public List<RoleView> listRoles() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId))
                .stream().map(role -> new RoleView(role.getId(), role.getRoleCode(), role.getRoleName(),
                        role.getDescription(), rolePermissionMapper.selectPermissionIds(role.getId())))
                .toList();
    }

    @Transactional
    public RoleView createRole(RoleUpsertRequest request) {
        SysRole role = new SysRole();
        role.setRoleCode(request.roleCode().trim().toUpperCase());
        role.setRoleName(request.roleName().trim());
        role.setDescription(request.description());
        try {
            roleMapper.insert(role);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.RESOURCE_CONFLICT, "角色编码已存在");
        }
        return new RoleView(role.getId(), role.getRoleCode(), role.getRoleName(),
                role.getDescription(), List.of());
    }

    @Transactional
    public RoleView updateRole(Long roleId, RoleUpsertRequest request) {
        SysRole role = requireRole(roleId);
        role.setRoleName(request.roleName().trim());
        role.setDescription(request.description());
        roleMapper.updateById(role);
        return new RoleView(role.getId(), role.getRoleCode(), role.getRoleName(),
                role.getDescription(), rolePermissionMapper.selectPermissionIds(roleId));
    }

    @Transactional
    public void deleteRole(Long roleId) {
        SysRole role = requireRole(roleId);
        if (BUILT_IN_ROLES.contains(role.getRoleCode())) {
            throw new BizException(ErrorCode.BUSINESS_RULE_VIOLATION, "内置角色不可删除");
        }
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleId, roleId));
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getRoleId, roleId));
        roleMapper.deleteById(roleId);
    }

    public List<PermissionView> listPermissions() {
        return permissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                        .orderByAsc(SysPermission::getId))
                .stream().map(p -> new PermissionView(p.getId(), p.getPermissionCode(),
                        p.getPermissionName()))
                .toList();
    }

    @Transactional
    public RoleView assignPermissions(Long roleId, List<Long> permissionIds) {
        requireRole(roleId);
        List<Long> safeIds = permissionIds == null ? List.of() : permissionIds;
        for (Long permissionId : safeIds) {
            if (permissionMapper.selectById(permissionId) == null) {
                throw new BizException(ErrorCode.INVALID_PARAMETER, "权限不存在：" + permissionId);
            }
        }
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleId, roleId));
        for (Long permissionId : safeIds) {
            SysRolePermission relation = new SysRolePermission();
            relation.setRoleId(roleId);
            relation.setPermissionId(permissionId);
            rolePermissionMapper.insert(relation);
        }
        SysRole role = requireRole(roleId);
        return new RoleView(role.getId(), role.getRoleCode(), role.getRoleName(),
                role.getDescription(), safeIds);
    }

    private SysRole requireRole(Long roleId) {
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "角色不存在");
        }
        return role;
    }

    private AdminUserView toView(SysUser user) {
        return new AdminUserView(user.getId(), user.getUsername(), user.getEmail(),
                user.getNickname(), user.getStatus(), userMapper.selectRoleCodes(user.getId()),
                user.getCreatedAt());
    }
}
