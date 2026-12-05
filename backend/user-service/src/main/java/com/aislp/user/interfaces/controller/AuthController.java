package com.aislp.user.interfaces.controller;

import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.user.application.service.AuthService;
import com.aislp.user.interfaces.dto.AuthDtos.LoginRequest;
import com.aislp.user.interfaces.dto.AuthDtos.MeResponse;
import com.aislp.user.interfaces.dto.AuthDtos.RefreshRequest;
import com.aislp.user.interfaces.dto.AuthDtos.RegisterRequest;
import com.aislp.user.interfaces.dto.AuthDtos.TokenResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 认证接口（网关 StripPrefix=1 后到达 /auth/**）。
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<Result<MeResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.ok(authService.register(request)));
    }

    @PostMapping("/login")
    public Result<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public Result<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return Result.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public Result<Map<String, Boolean>> logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
        return Result.ok(Map.of("revoked", true));
    }

    @GetMapping("/me")
    public Result<MeResponse> me() {
        return Result.ok(authService.me(UserContext.requireUserId()));
    }
}
