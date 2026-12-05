package com.aislp.ai.interfaces.controller;

import com.aislp.ai.application.AiService;
import com.aislp.ai.interfaces.dto.AiDtos.AnalyticsQueryRequest;
import com.aislp.ai.interfaces.dto.AiDtos.AnalyticsQueryResponse;
import com.aislp.ai.interfaces.dto.AiDtos.ChatRequest;
import com.aislp.ai.interfaces.dto.AiDtos.ChatResponse;
import com.aislp.ai.interfaces.dto.AiDtos.ConfirmRequest;
import com.aislp.ai.interfaces.dto.AiDtos.ConfirmResponse;
import com.aislp.ai.interfaces.dto.AiDtos.ConversationDetail;
import com.aislp.ai.interfaces.dto.AiDtos.ConversationView;
import com.aislp.ai.interfaces.dto.AiDtos.CreateConversationRequest;
import com.aislp.ai.interfaces.dto.AiDtos.ReportRequest;
import com.aislp.ai.interfaces.dto.AiDtos.ReportView;
import com.aislp.ai.interfaces.dto.AiDtos.SuggestionRequest;
import com.aislp.ai.interfaces.dto.AiDtos.SuggestionResponse;
import com.aislp.core.api.PageResult;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @PostMapping("/conversations")
    public ResponseEntity<Result<ConversationView>> createConversation(
            @RequestBody(required = false) CreateConversationRequest request) {
        CreateConversationRequest safe = request == null ? new CreateConversationRequest("新会话") : request;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Result.ok(aiService.createConversation(UserContext.requireUserId(), safe)));
    }

    @GetMapping("/conversations")
    public Result<PageResult<ConversationView>> listConversations(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(aiService.listConversations(UserContext.requireUserId(), page, size));
    }

    @GetMapping("/conversations/{conversationId}")
    public Result<ConversationDetail> getConversation(@PathVariable String conversationId) {
        return Result.ok(aiService.getConversation(UserContext.requireUserId(), conversationId));
    }

    @DeleteMapping("/conversations/{conversationId}")
    public Result<Map<String, Boolean>> deleteConversation(@PathVariable String conversationId) {
        aiService.deleteConversation(UserContext.requireUserId(), conversationId);
        return Result.ok(Map.of("deleted", true));
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public Result<ChatResponse> sendMessage(@PathVariable String conversationId,
                                            @Valid @RequestBody com.aislp.ai.interfaces.dto.AiDtos.SendMessageRequest request) {
        return Result.ok(aiService.chat(UserContext.requireUserId(),
                new ChatRequest(conversationId, request.content())));
    }

    @PostMapping("/chat")
    public Result<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return Result.ok(aiService.chat(UserContext.requireUserId(), request));
    }

    @GetMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(@RequestParam String content,
                               @RequestParam(required = false) String conversationId) {
        return aiService.stream(UserContext.requireUserId(), conversationId, content)
                .timeout(Duration.ofSeconds(120));
    }

    @PostMapping("/links/suggestions")
    public Result<SuggestionResponse> suggest(@Valid @RequestBody SuggestionRequest request) {
        return Result.ok(aiService.suggest(UserContext.requireUserId(), request));
    }

    @PostMapping("/links/confirm")
    public Result<ConfirmResponse> confirm(@Valid @RequestBody ConfirmRequest request) {
        return Result.ok(aiService.confirm(UserContext.requireUserId(),
                request.suggestionId(), request.confirmed()));
    }

    @PostMapping("/analytics/query")
    public Result<AnalyticsQueryResponse> analyticsQuery(@Valid @RequestBody AnalyticsQueryRequest request) {
        return Result.ok(aiService.analyticsQuery(UserContext.requireUserId(), request));
    }

    @PostMapping("/reports")
    public ResponseEntity<Result<ReportView>> createReport(@Valid @RequestBody ReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Result.ok(aiService.createReport(UserContext.requireUserId(), request)));
    }

    @GetMapping("/reports")
    public Result<PageResult<ReportView>> listReports(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(aiService.listReports(UserContext.requireUserId(), page, size));
    }

    @GetMapping("/reports/{reportId}")
    public Result<ReportView> getReport(@PathVariable String reportId) {
        return Result.ok(aiService.getReport(UserContext.requireUserId(), reportId));
    }
}
