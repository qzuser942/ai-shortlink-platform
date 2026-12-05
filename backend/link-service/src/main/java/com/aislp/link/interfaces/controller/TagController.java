package com.aislp.link.interfaces.controller;

import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.link.application.service.TagAppService;
import com.aislp.link.interfaces.dto.LinkDtos.TagRequest;
import com.aislp.link.interfaces.dto.LinkDtos.TagView;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagAppService tagAppService;

    @GetMapping
    public Result<List<TagView>> list() {
        return Result.ok(tagAppService.list(UserContext.requireUserId()));
    }

    @PostMapping
    public ResponseEntity<Result<TagView>> create(@Valid @RequestBody TagRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Result.ok(tagAppService.create(UserContext.requireUserId(), request)));
    }

    @PutMapping("/{tagId}")
    public Result<TagView> rename(@PathVariable Long tagId, @Valid @RequestBody TagRequest request) {
        return Result.ok(tagAppService.rename(UserContext.requireUserId(), tagId, request));
    }

    @DeleteMapping("/{tagId}")
    public Result<Map<String, Boolean>> delete(@PathVariable Long tagId) {
        tagAppService.delete(UserContext.requireUserId(), tagId);
        return Result.ok(Map.of("deleted", true));
    }
}
