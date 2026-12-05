package com.aislp.link.interfaces.controller;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.PageResult;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.link.application.service.LinkAppService;
import com.aislp.link.application.service.RiskAppService;
import com.aislp.link.interfaces.dto.LinkDtos.LinkSummary;
import com.aislp.link.interfaces.dto.LinkDtos.RiskReviewRequest;
import com.aislp.link.interfaces.dto.LinkDtos.RiskView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理员治理接口（API 6.6 / 6.7）：要求 ROLE_ADMIN。
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminLinkController {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final LinkAppService linkAppService;

    @GetMapping("/links")
    public Result<PageResult<LinkSummary>> listLinks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String keyword) {
        requireAdmin();
        return Result.ok(linkAppService.adminList(page, size, userId, keyword));
    }

    @DeleteMapping("/links/{linkId}")
    public Result<Map<String, Boolean>> deleteLink(@PathVariable Long linkId) {
        requireAdmin();
        linkAppService.adminBlock(linkId, true);
        return Result.ok(Map.of("blocked", true));
    }

    @PutMapping("/links/{linkId}/block")
    public Result<Map<String, Boolean>> block(@PathVariable Long linkId) {
        requireAdmin();
        linkAppService.adminBlock(linkId, true);
        return Result.ok(Map.of("blocked", true));
    }

    @PutMapping("/links/{linkId}/unblock")
    public Result<Map<String, Boolean>> unblock(@PathVariable Long linkId) {
        requireAdmin();
        linkAppService.adminBlock(linkId, false);
        return Result.ok(Map.of("unblocked", true));
    }

    private void requireAdmin() {
        if (!UserContext.hasRole(ROLE_ADMIN)) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
        }
    }

    @RestController
    @RequestMapping("/admin/risks")
    @RequiredArgsConstructor
    public static class AdminRiskController {

        private final RiskAppService riskAppService;

        @GetMapping
        public Result<PageResult<RiskView>> list(
                @RequestParam(defaultValue = "1") int page,
                @RequestParam(defaultValue = "20") int size,
                @RequestParam(required = false) String reviewStatus,
                @RequestParam(required = false) String riskLevel) {
            if (!UserContext.hasRole(ROLE_ADMIN)) {
                throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
            }
            return Result.ok(riskAppService.list(page, size, reviewStatus, riskLevel));
        }

        @GetMapping("/{riskRecordId}")
        public Result<RiskView> get(@PathVariable String riskRecordId) {
            if (!UserContext.hasRole(ROLE_ADMIN)) {
                throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
            }
            return Result.ok(riskAppService.get(riskRecordId));
        }

        @PostMapping("/{riskRecordId}/review")
        public Result<RiskView> review(@PathVariable String riskRecordId,
                                       @Valid @RequestBody RiskReviewRequest request) {
            if (!UserContext.hasRole(ROLE_ADMIN)) {
                throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
            }
            return Result.ok(riskAppService.review(UserContext.requireUserId(), riskRecordId, request));
        }
    }
}
