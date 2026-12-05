package com.aislp.user.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.security.JwtProperties;
import com.aislp.security.JwtTokenService;
import com.aislp.user.infrastructure.persistence.entity.SysRefreshToken;
import com.aislp.user.infrastructure.persistence.entity.SysRole;
import com.aislp.user.infrastructure.persistence.entity.SysUser;
import com.aislp.user.infrastructure.persistence.mapper.SysRefreshTokenMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysRoleMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysUserMapper;
import com.aislp.user.infrastructure.persistence.mapper.SysUserRoleMapper;
import com.aislp.user.interfaces.dto.AuthDtos.LoginRequest;
import com.aislp.user.interfaces.dto.AuthDtos.MeResponse;
import com.aislp.user.interfaces.dto.AuthDtos.RegisterRequest;
import com.aislp.user.interfaces.dto.AuthDtos.TokenResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TC-001~003：注册、登录、Token 刷新（SRS 27）。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private SysRoleMapper roleMapper;
    @Mock
    private SysUserRoleMapper userRoleMapper;
    @Mock
    private SysRefreshTokenMapper refreshTokenMapper;
    @Mock
    private AuditLogService auditLogService;

    private PasswordEncoder passwordEncoder;
    private JwtProperties jwtProperties;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret("test-secret-must-be-at-least-32-bytes-long");
        jwtProperties.setIssuer("aislp");
        jwtProperties.setAccessTokenTtlSeconds(1800);
        jwtProperties.setRefreshTokenTtlSeconds(604800);
        JwtTokenService jwtTokenService = new JwtTokenService(jwtProperties);
        authService = new AuthService(userMapper, roleMapper, userRoleMapper, refreshTokenMapper,
                passwordEncoder, jwtTokenService, jwtProperties, auditLogService);
    }

    @Test
    @DisplayName("TC-001 注册成功：密码 BCrypt 落库、默认分配 ROLE_USER")
    void registerSuccess() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(100L);
            return 1;
        });
        SysRole role = new SysRole();
        role.setId(1L);
        role.setRoleCode("ROLE_USER");
        when(roleMapper.selectOne(any())).thenReturn(role);
        when(userMapper.selectRoleCodes(100L)).thenReturn(List.of("ROLE_USER"));
        when(userMapper.selectPermissionCodes(100L)).thenReturn(List.of("shortlink:create"));

        MeResponse response = authService.register(
                new RegisterRequest("tester", "tester@example.com", "Passw0rd!"));

        assertThat(response.userId()).isEqualTo(100L);
        assertThat(response.roles()).containsExactly("ROLE_USER");
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isNotEqualTo("Passw0rd!");
        assertThat(passwordEncoder.matches("Passw0rd!", captor.getValue().getPasswordHash())).isTrue();
        verify(userRoleMapper).insert(any(com.aislp.user.infrastructure.persistence.entity.SysUserRole.class));
    }

    @Test
    @DisplayName("TC-001 注册重名：USERNAME_TAKEN")
    void registerDuplicateUsername() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("tester", "tester@example.com", "Passw0rd!")))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.USERNAME_TAKEN);
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    @DisplayName("TC-002 登录成功：签发 Access + Refresh，Refresh 落库")
    void loginSuccess() {
        SysUser user = normalUser();
        when(userMapper.selectOne(any())).thenReturn(user);
        when(userMapper.selectRoleCodes(1L)).thenReturn(List.of("ROLE_USER"));

        TokenResponse response = authService.login(new LoginRequest("tester", "Passw0rd!"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).contains(".");
        assertThat(response.expiresIn()).isEqualTo(1800);
        verify(refreshTokenMapper).insert(any(SysRefreshToken.class));
    }

    @Test
    @DisplayName("TC-002 登录失败：密码错误 INVALID_CREDENTIALS，且记录失败审计")
    void loginWrongPassword() {
        when(userMapper.selectOne(any())).thenReturn(normalUser());

        assertThatThrownBy(() -> authService.login(new LoginRequest("tester", "wrong-password")))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
        verify(auditLogService).record(any(), anyString(), any(Boolean.class), any());
    }

    @Test
    @DisplayName("TC-002 登录失败：账号禁用 USER_DISABLED")
    void loginDisabled() {
        SysUser user = normalUser();
        user.setStatus("DISABLED");
        when(userMapper.selectOne(any())).thenReturn(user);

        assertThatThrownBy(() -> authService.login(new LoginRequest("tester", "Passw0rd!")))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.USER_DISABLED);
    }

    @Test
    @DisplayName("TC-003 刷新成功：旧 Token 撤销并换发新 Token")
    void refreshRotatesToken() throws Exception {
        String secret = "refresh-secret-value";
        SysRefreshToken record = new SysRefreshToken();
        record.setTokenId("token-1");
        record.setUserId(1L);
        record.setTokenHash(sha256(secret));
        record.setRevoked(0);
        record.setExpiresAt(LocalDateTime.now().plusDays(1));

        when(refreshTokenMapper.selectOne(any())).thenReturn(record);
        when(userMapper.selectById(1L)).thenReturn(normalUser());
        when(userMapper.selectRoleCodes(1L)).thenReturn(List.of("ROLE_USER"));

        TokenResponse response = authService.refresh("token-1." + secret);

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotEqualTo("token-1." + secret);
        assertThat(record.getRevoked()).isEqualTo(1);
        verify(refreshTokenMapper).updateById(record);
    }

    @Test
    @DisplayName("TC-003 刷新失败：已撤销 Token 返回 TOKEN_INVALID")
    void refreshRevoked() {
        SysRefreshToken record = new SysRefreshToken();
        record.setTokenId("token-2");
        record.setRevoked(1);
        record.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(refreshTokenMapper.selectOne(any())).thenReturn(record);

        assertThatThrownBy(() -> authService.refresh("token-2.anything"))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.TOKEN_INVALID);
    }

    private SysUser normalUser() {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setStatus("NORMAL");
        user.setPasswordHash(passwordEncoder.encode("Passw0rd!"));
        return user;
    }

    private String sha256(String raw) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
