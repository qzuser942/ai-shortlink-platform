package com.aislp.user.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.security.JwtProperties;
import com.aislp.security.JwtTokenService;
import com.aislp.user.infrastructure.persistence.entity.SysRefreshToken;
import com.aislp.user.infrastructure.persistence.entity.SysRole;
import com.aislp.user.infrastructure.persistence.entity.SysUser;
import com.aislp.user.infrastructure.persistence.entity.SysUserRole;
import com.aislp.user.infrastructure.persistence.mapper.SysRefreshTokenMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysRoleMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysUserMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysUserRoleMapper;
import com.aislp.user.interfaces.dto.AuthDtos.LoginRequest;
import com.aislp.user.interfaces.dto.AuthDtos.MeResponse;
import com.aislp.user.interfaces.dto.AuthDtos.RegisterRequest;
import com.aislp.user.interfaces.dto.AuthDtos.TokenResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 注册 / 登录 / 刷新 / 注销（SRS 7.1.2、API 5.1–5.2）。
 * Refresh Token 采用"tokenId.secret"结构，只落库 secret 的 SHA-256，支持轮换与撤销。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String DEFAULT_ROLE = "ROLE_USER";
    private static final String STATUS_NORMAL = "NORMAL";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRefreshTokenMapper refreshTokenMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final JwtProperties jwtProperties;
    private final AuditLogService auditLogService;

    @Transactional
    public MeResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username)) > 0) {
            throw new BizException(ErrorCode.USERNAME_TAKEN, "用户名已存在");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getEmail, email)) > 0) {
            throw new BizException(ErrorCode.EMAIL_TAKEN, "邮箱已存在");
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setNickname(username);
        user.setStatus(STATUS_NORMAL);
        user.setDeleted(0);
        userMapper.insert(user);

        SysRole role = roleMapper.selectOne(
                new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, DEFAULT_ROLE));
        if (role != null) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(user.getId());
            relation.setRoleId(role.getId());
            userRoleMapper.insert(relation);
        }
        auditLogService.record(user.getId(), "USER_REGISTER", true,
                java.util.Map.of("username", user.getUsername()));
        return buildMe(user);
    }

    public TokenResponse login(LoginRequest request) {
        String account = request.account().trim();
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .and(w -> w.eq(SysUser::getUsername, account).or().eq(SysUser::getEmail, account))
                .last("limit 1"));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditLogService.record(null, "USER_LOGIN", false,
                    java.util.Map.of("account", account, "reason", "INVALID_CREDENTIALS"));
            throw new BizException(ErrorCode.INVALID_CREDENTIALS, "账号或密码不正确");
        }
        if (!STATUS_NORMAL.equals(user.getStatus())) {
            auditLogService.record(user.getId(), "USER_LOGIN", false,
                    java.util.Map.of("reason", "USER_DISABLED"));
            throw new BizException(ErrorCode.USER_DISABLED, "账号已被禁用");
        }
        auditLogService.record(user.getId(), "USER_LOGIN", true,
                java.util.Map.of("account", account));
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse refresh(String refreshToken) {
        SysRefreshToken record = requireRefreshRecord(refreshToken);
        record.setRevoked(1);
        record.setLastUsedAt(LocalDateTime.now());
        refreshTokenMapper.updateById(record);

        SysUser user = userMapper.selectById(record.getUserId());
        if (user == null || !STATUS_NORMAL.equals(user.getStatus())) {
            throw new BizException(ErrorCode.USER_DISABLED, "账号不可用");
        }
        return issueTokens(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        SysRefreshToken record = requireRefreshRecord(refreshToken);
        record.setRevoked(1);
        record.setLastUsedAt(LocalDateTime.now());
        refreshTokenMapper.updateById(record);
        auditLogService.record(record.getUserId(), "USER_LOGOUT", true, java.util.Map.of());
    }

    public MeResponse me(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在");
        }
        return buildMe(user);
    }

    public TokenResponse issueTokens(SysUser user) {
        List<String> roles = userMapper.selectRoleCodes(user.getId());
        String accessToken = jwtTokenService.issueAccessToken(user.getId(), user.getUsername(),
                roles.stream().collect(Collectors.toSet()));
        String refreshToken = createRefreshRecord(user.getId());
        return new TokenResponse(accessToken, refreshToken, "Bearer", jwtTokenService.accessTtlSeconds());
    }

    private MeResponse buildMe(SysUser user) {
        List<String> roles = userMapper.selectRoleCodes(user.getId());
        List<String> permissions = userMapper.selectPermissionCodes(user.getId());
        return new MeResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.getNickname(), user.getAvatarUrl(), roles, permissions);
    }

    private String createRefreshRecord(Long userId) {
        String tokenId = UUID.randomUUID().toString();
        String secret = randomSecret();
        SysRefreshToken record = new SysRefreshToken();
        record.setTokenId(tokenId);
        record.setUserId(userId);
        record.setTokenHash(sha256(secret));
        record.setExpiresAt(LocalDateTime.now().plusSeconds(jwtProperties.getRefreshTokenTtlSeconds()));
        record.setRevoked(0);
        refreshTokenMapper.insert(record);
        return tokenId + "." + secret;
    }

    private SysRefreshToken requireRefreshRecord(String refreshToken) {
        if (!StringUtils.hasText(refreshToken) || !refreshToken.contains(".")) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "Refresh Token 格式非法");
        }
        String[] parts = refreshToken.split("\\.", 2);
        SysRefreshToken record = refreshTokenMapper.selectOne(
                new LambdaQueryWrapper<SysRefreshToken>().eq(SysRefreshToken::getTokenId, parts[0]));
        if (record == null || Integer.valueOf(1).equals(record.getRevoked())) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "Refresh Token 已失效");
        }
        if (record.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED, "Refresh Token 已过期");
        }
        if (!MessageDigest.isEqual(record.getTokenHash().getBytes(StandardCharsets.UTF_8),
                sha256(parts[1]).getBytes(StandardCharsets.UTF_8))) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "Refresh Token 校验失败");
        }
        return record;
    }

    private String randomSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public Set<String> rolesOf(Long userId) {
        return Set.copyOf(userMapper.selectRoleCodes(userId));
    }
}
