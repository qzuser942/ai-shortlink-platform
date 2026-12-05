package com.aislp.user.interfaces.controller;

import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.user.application.service.UserAccountService;
import com.aislp.user.interfaces.dto.AuthDtos.MeResponse;
import com.aislp.user.interfaces.dto.UserDtos.ChangePasswordRequest;
import com.aislp.user.interfaces.dto.UserDtos.UpdateProfileRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserAccountService userAccountService;

    @GetMapping
    public Result<MeResponse> me() {
        return Result.ok(userAccountService.me(UserContext.requireUserId()));
    }

    @PutMapping
    public Result<MeResponse> update(@Valid @RequestBody UpdateProfileRequest request) {
        return Result.ok(userAccountService.updateProfile(UserContext.requireUserId(), request));
    }

    @PutMapping("/password")
    public Result<Map<String, Boolean>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userAccountService.changePassword(UserContext.requireUserId(), request);
        return Result.ok(Map.of("changed", true));
    }
}
