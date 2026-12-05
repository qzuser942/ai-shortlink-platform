package com.aislp.user.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.user.infrastructure.persistence.entity.SysRefreshToken;
import com.aislp.user.infrastructure.persistence.entity.SysUser;
import com.aislp.user.infrastructure.persistence.mapper.SysRefreshTokenMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysUserMapper;
import com.aislp.user.interfaces.dto.AuthDtos.MeResponse;
import com.aislp.user.interfaces.dto.UserDtos.ChangePasswordRequest;
import com.aislp.user.interfaces.dto.UserDtos.UpdateProfileRequest;
import com.aislp.user.interfaces.dto.UserDtos.UserStatusResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 个人资料、改密、内部状态与权限查询（API 5.2、10.1）。
 */
@Service
@RequiredArgsConstructor
public class UserAccountService {

    private static final String STATUS_DISABLED = "DISABLED";

    private final SysUserMapper userMapper;
    private final SysRefreshTokenMapper refreshTokenMapper;
    private final PasswordEncoder passwordEncoder;

    public MeResponse me(Long userId) {
        return toMe(requireUser(userId));
    }

    @Transactional
    public MeResponse updateProfile(Long userId, UpdateProfileRequest request) {
        SysUser user = requireUser(userId);
        if (StringUtils.hasText(request.username()) && !Objects.equals(request.username(), user.getUsername())) {
            Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, request.username())
                    .ne(SysUser::getId, userId));
            if (exists > 0) {
                throw new BizException(ErrorCode.USERNAME_TAKEN, "用户名已存在");
            }
            user.setUsername(request.username().trim());
        }
        if (StringUtils.hasText(request.email()) && !Objects.equals(request.email(), user.getEmail())) {
            String email = request.email().trim().toLowerCase();
            Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getEmail, email)
                    .ne(SysUser::getId, userId));
            if (exists > 0) {
                throw new BizException(ErrorCode.EMAIL_TAKEN, "邮箱已存在");
            }
            user.setEmail(email);
        }
        if (request.nickname() != null) {
            user.setNickname(request.nickname());
        }
        if (request.avatarUrl() != null) {
            user.setAvatarUrl(request.avatarUrl());
        }
        userMapper.updateById(user);
        return toMe(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        SysUser user = requireUser(userId);
        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.INVALID_CREDENTIALS, "原密码不正确");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.BUSINESS_RULE_VIOLATION, "新密码不能与原密码相同");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userMapper.updateById(user);

        // 改密后撤销全部 Refresh Token（SRS 7.1.2：凭证变更需重新登录）
        refreshTokenMapper.update(null, new LambdaUpdateWrapper<SysRefreshToken>()
                .eq(SysRefreshToken::getUserId, userId)
                .set(SysRefreshToken::getRevoked, 1));
    }

    public UserStatusResponse status(Long userId) {
        SysUser user = userMapper.selectById(userId);
        return new UserStatusResponse(userId, user == null ? STATUS_DISABLED : user.getStatus());
    }

    public List<String> permissions(Long userId) {
        return userMapper.selectPermissionCodes(userId);
    }

    public List<String> roles(Long userId) {
        return userMapper.selectRoleCodes(userId);
    }

    private SysUser requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private MeResponse toMe(SysUser user) {
        return new MeResponse(user.getId(), user.getUsername(), user.getEmail(), user.getNickname(),
                user.getAvatarUrl(), userMapper.selectRoleCodes(user.getId()),
                userMapper.selectPermissionCodes(user.getId()));
    }
}
