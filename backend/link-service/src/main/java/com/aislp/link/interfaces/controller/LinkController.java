package com.aislp.link.interfaces.controller;

import com.aislp.core.api.PageResult;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.link.application.service.LinkAppService;
import com.aislp.link.interfaces.dto.LinkDtos.AttachTagsRequest;
import com.aislp.link.interfaces.dto.LinkDtos.CreateLinkRequest;
import com.aislp.link.interfaces.dto.LinkDtos.LinkDetail;
import com.aislp.link.interfaces.dto.LinkDtos.LinkSummary;
import com.aislp.link.interfaces.dto.LinkDtos.UpdateLinkRequest;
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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/links")
@RequiredArgsConstructor
public class LinkController {

    private final LinkAppService linkAppService;

    @PostMapping
    public ResponseEntity<Result<LinkDetail>> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateLinkRequest request) {
        LinkDetail detail = linkAppService.create(UserContext.requireUserId(), request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.ok(detail));
    }

    @GetMapping
    public Result<PageResult<LinkSummary>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String groupName,
            @RequestParam(required = false) String keyword) {
        return Result.ok(linkAppService.list(UserContext.requireUserId(), page, size,
                status, groupName, keyword));
    }

    @GetMapping("/{linkId}")
    public Result<LinkDetail> detail(@PathVariable Long linkId) {
        return Result.ok(linkAppService.detail(UserContext.requireUserId(), linkId));
    }

    @PutMapping("/{linkId}")
    public Result<LinkDetail> update(@PathVariable Long linkId,
                                     @Valid @RequestBody UpdateLinkRequest request) {
        return Result.ok(linkAppService.update(UserContext.requireUserId(), linkId, request));
    }

    @DeleteMapping("/{linkId}")
    public Result<Map<String, Boolean>> delete(@PathVariable Long linkId) {
        linkAppService.delete(UserContext.requireUserId(), linkId);
        return Result.ok(Map.of("deleted", true));
    }

    @PutMapping("/{linkId}/enable")
    public Result<Map<String, Boolean>> enable(@PathVariable Long linkId) {
        linkAppService.changeStatus(UserContext.requireUserId(), linkId, "ACTIVE");
        return Result.ok(Map.of("enabled", true));
    }

    @PutMapping("/{linkId}/disable")
    public Result<Map<String, Boolean>> disable(@PathVariable Long linkId) {
        linkAppService.changeStatus(UserContext.requireUserId(), linkId, "DISABLED");
        return Result.ok(Map.of("disabled", true));
    }

    @PostMapping("/{linkId}/tags")
    public Result<Map<String, Boolean>> attachTags(@PathVariable Long linkId,
                                                   @RequestBody AttachTagsRequest request) {
        linkAppService.attachTags(UserContext.requireUserId(), linkId, request.tagIds());
        return Result.ok(Map.of("attached", true));
    }
}
