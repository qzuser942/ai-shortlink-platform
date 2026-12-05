package com.aislp.ai.application;

import com.aislp.ai.infrastructure.AiRepository;
import com.aislp.ai.infrastructure.AnalyticsInternalClient;
import com.aislp.ai.infrastructure.LinkInternalClient;
import com.aislp.ai.interfaces.dto.AiDtos.AnalyticsQueryRequest;
import com.aislp.ai.interfaces.dto.AiDtos.AnalyticsQueryResponse;
import com.aislp.ai.interfaces.dto.AiDtos.ChatRequest;
import com.aislp.ai.interfaces.dto.AiDtos.ChatResponse;
import com.aislp.ai.interfaces.dto.AiDtos.ConfirmResponse;
import com.aislp.ai.interfaces.dto.AiDtos.ConversationDetail;
import com.aislp.ai.interfaces.dto.AiDtos.ConversationView;
import com.aislp.ai.interfaces.dto.AiDtos.CreateConversationRequest;
import com.aislp.ai.interfaces.dto.AiDtos.ReportRequest;
import com.aislp.ai.interfaces.dto.AiDtos.ReportView;
import com.aislp.ai.interfaces.dto.AiDtos.SuggestionRequest;
import com.aislp.ai.interfaces.dto.AiDtos.SuggestionResponse;
import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.PageResult;
import com.aislp.core.trace.TraceContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AI 用例（API 9.x）：会话、对话、创建建议、确认创建、统计问答、运营报告。
 * 无有效 AI_API_KEY 时，模型调用统一降级为 503 AI_MODEL_UNAVAILABLE。
 */
@Slf4j
@Service
public class AiService {

    private static final String SUGGESTION_KEY = "ai:suggestion:";
    private static final String SYSTEM_PROMPT = """
            你是短链接平台的运营助手。回答简洁、只基于给定事实，不编造统计数据。
            涉及创建短链接时必须由用户确认，不得直接执行。
            """;

    private final AiRepository repository;
    private final ChatClient chatClient;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final LinkInternalClient linkInternalClient;
    private final AnalyticsInternalClient analyticsInternalClient;

    @Value("${spring.ai.openai.chat.options.model:gpt-4o-mini}")
    private String modelName;

    @Value("${app.ai.suggestion-ttl-minutes:30}")
    private long suggestionTtlMinutes;

    @Value("${app.ai.max-context-messages:20}")
    private int maxContextMessages;

    @Value("${app.ai.price-per-1k-input:0.00015}")
    private java.math.BigDecimal promptPricePer1k;

    @Value("${app.ai.price-per-1k-output:0.0006}")
    private java.math.BigDecimal completionPricePer1k;

    public AiService(AiRepository repository, ChatClient.Builder builder,
                     StringRedisTemplate redisTemplate, ObjectMapper objectMapper,
                     LinkInternalClient linkInternalClient,
                     AnalyticsInternalClient analyticsInternalClient) {
        this.repository = repository;
        this.chatClient = builder.build();
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.linkInternalClient = linkInternalClient;
        this.analyticsInternalClient = analyticsInternalClient;
    }

    public ConversationView createConversation(Long userId, CreateConversationRequest request) {
        String id = "conv_" + UUID.randomUUID().toString().replace("-", "");
        repository.insertConversation(id, userId, request.title() == null ? "新会话" : request.title());
        return repository.findConversation(id, userId)
                .orElseThrow(() -> new BizException(ErrorCode.INTERNAL_ERROR, "会话创建失败"));
    }

    public PageResult<ConversationView> listConversations(Long userId, int page, int size) {
        return repository.listConversations(userId, page, Math.min(size, 100));
    }

    public ConversationDetail getConversation(Long userId, String conversationId) {
        ConversationView view = repository.findConversation(conversationId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.RESOURCE_NOT_FOUND, "会话不存在"));
        return new ConversationDetail(view, repository.listMessages(conversationId, maxContextMessages));
    }

    public void deleteConversation(Long userId, String conversationId) {
        repository.findConversation(conversationId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.RESOURCE_NOT_FOUND, "会话不存在"));
        repository.archiveConversation(conversationId, userId);
    }

    public ChatResponse chat(Long userId, ChatRequest request) {
        String conversationId = request.conversationId() == null
                ? createConversation(userId, new CreateConversationRequest("新会话")).conversationId()
                : request.conversationId();
        repository.findConversation(conversationId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.RESOURCE_NOT_FOUND, "会话不存在"));

        appendUserMessage(conversationId, request.content());
        long start = System.currentTimeMillis();
        String requestId = newRequestId();
        String answer;
        org.springframework.ai.chat.model.ChatResponse response;
        try {
            response = chatClient.prompt().system(SYSTEM_PROMPT)
                    .user(request.content()).call().chatResponse();
            answer = response.getResult().getOutput().getText();
        } catch (Exception ex) {
            repository.insertRequestLog(requestId, userId, conversationId, null, "MODEL",
                    modelName, "FAILURE", System.currentTimeMillis() - start,
                    ErrorCode.AI_MODEL_UNAVAILABLE.code(), TraceContext.current());
            log.warn("模型调用失败", ex);
            throw new BizException(ErrorCode.AI_MODEL_UNAVAILABLE, "AI 模型暂不可用");
        }
        repository.insertRequestLog(requestId, userId, conversationId, null, "MODEL",
                modelName, "SUCCESS", System.currentTimeMillis() - start, null, TraceContext.current());
        recordUsage(requestId, userId, response);
        appendAssistantMessage(conversationId, answer);
        return new ChatResponse(conversationId, answer, modelName);
    }

    public Flux<String> stream(Long userId, String conversationId, String content) {
        String convId = conversationId;
        if (convId == null) {
            convId = createConversation(userId, new CreateConversationRequest("新会话")).conversationId();
        }
        repository.findConversation(convId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.RESOURCE_NOT_FOUND, "会话不存在"));
        appendUserMessage(convId, content);
        StringBuilder buffer = new StringBuilder();
        String finalConvId = convId;
        return chatClient.prompt().system(SYSTEM_PROMPT).user(content).stream().content()
                .doOnNext(buffer::append)
                .doOnComplete(() -> appendAssistantMessage(finalConvId, buffer.toString()))
                .onErrorMap(ex -> new BizException(ErrorCode.AI_MODEL_UNAVAILABLE, "AI 模型暂不可用"));
    }

    public SuggestionResponse suggest(Long userId, SuggestionRequest request) {
        String suggestionId = "sug_" + UUID.randomUUID().toString().replace("-", "");
        String title;
        try {
            title = chatClient.prompt().system("只输出一个不超过 30 字的短链接标题，不要引号。")
                    .user(request.url() + (request.hint() == null ? "" : " " + request.hint()))
                    .call().content();
        } catch (Exception ex) {
            title = "短链接-" + suggestionId.substring(4, 10);
        }
        if (title == null || title.isBlank()) {
            title = "短链接-" + suggestionId.substring(4, 10);
        }
        String description = request.hint() == null ? "" : request.hint();
        String expireAt = LocalDateTime.now().plusMinutes(suggestionTtlMinutes).toString();
        SuggestionResponse suggestion = new SuggestionResponse(suggestionId, title.trim(),
                description, request.url(), List.of(), expireAt);
        try {
            redisTemplate.opsForValue().set(SUGGESTION_KEY + suggestionId,
                    objectMapper.writeValueAsString(suggestion), Duration.ofMinutes(suggestionTtlMinutes));
        } catch (Exception ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "建议保存失败");
        }
        return suggestion;
    }

    public ConfirmResponse confirm(Long userId, String suggestionId, boolean confirmed) {
        String raw = redisTemplate.opsForValue().get(SUGGESTION_KEY + suggestionId);
        if (raw == null) {
            throw new BizException(ErrorCode.SUGGESTION_CONSUMED, "建议已失效或已被消费");
        }
        if (!confirmed) {
            redisTemplate.delete(SUGGESTION_KEY + suggestionId);
            return new ConfirmResponse(false, null, null, null);
        }
        try {
            SuggestionResponse suggestion = objectMapper.readValue(raw, SuggestionResponse.class);
            var result = linkInternalClient.create(userId, suggestionId,
                    new LinkInternalClient.CreateLinkRequest(suggestion.originalUrl(),
                            suggestion.title(), suggestion.description(), null, List.of(), null));
            redisTemplate.delete(SUGGESTION_KEY + suggestionId);
            Map<String, Object> data = result.data();
            return new ConfirmResponse(true,
                    data == null ? null : Long.valueOf(String.valueOf(data.get("linkId"))),
                    data == null ? null : String.valueOf(data.get("shortCode")),
                    data == null ? null : String.valueOf(data.get("shortUrl")));
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("确认创建失败 suggestionId={}", suggestionId, ex);
            throw new BizException(ErrorCode.DEPENDENCY_UNAVAILABLE, "创建短链接失败，请稍后重试");
        }
    }

    public AnalyticsQueryResponse analyticsQuery(Long userId, AnalyticsQueryRequest request) {
        LocalDate end = request.endDate() == null ? LocalDate.now() : request.endDate();
        LocalDate start = request.startDate() == null ? end.minusDays(6) : request.startDate();
        Map<String, Object> facts;
        try {
            var result = analyticsInternalClient.overview(userId, start.toString(), end.toString());
            facts = result.data();
        } catch (Exception ex) {
            throw new BizException(ErrorCode.DEPENDENCY_UNAVAILABLE, "统计服务不可用");
        }
        String answer;
        try {
            answer = chatClient.prompt().system(SYSTEM_PROMPT)
                    .user("统计事实：" + facts + "\n问题：" + request.question())
                    .call().content();
        } catch (Exception ex) {
            throw new BizException(ErrorCode.AI_MODEL_UNAVAILABLE, "AI 模型暂不可用");
        }
        return new AnalyticsQueryResponse(answer, facts);
    }

    public ReportView createReport(Long userId, ReportRequest request) {
        LocalDate end = request.endDate() == null ? LocalDate.now() : request.endDate();
        LocalDate start = request.startDate() == null ? end.minusDays(6) : request.startDate();
        Map<String, Object> facts;
        try {
            facts = analyticsInternalClient.overview(userId, start.toString(), end.toString()).data();
        } catch (Exception ex) {
            throw new BizException(ErrorCode.DEPENDENCY_UNAVAILABLE, "统计服务不可用");
        }
        String content;
        String status = "SUCCESS";
        try {
            content = chatClient.prompt().system(SYSTEM_PROMPT)
                    .user("请根据以下统计事实生成一份简明运营报告，包含结论与 3 条建议：\n" + facts)
                    .call().content();
        } catch (Exception ex) {
            content = "统计概览：" + facts;
            status = "FAILED";
        }
        String reportId = "rep_" + UUID.randomUUID().toString().replace("-", "");
        repository.insertReport(reportId, userId, request.reportType(),
                request.reportType() + "运营报告", start.atStartOfDay().toString(),
                end.atTime(23, 59, 59).toString(), toJson(facts), content, status, modelName);
        return repository.findReport(reportId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.INTERNAL_ERROR, "报告创建失败"));
    }

    public PageResult<ReportView> listReports(Long userId, int page, int size) {
        return repository.listReports(userId, page, Math.min(size, 100));
    }

    public ReportView getReport(Long userId, String reportId) {
        return repository.findReport(reportId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.RESOURCE_NOT_FOUND, "报告不存在"));
    }

    /**
     * Token 用量与费用（DB 9.5）：单价来自配置，默认按 gpt-4o-mini 量级估算，可按供应商替换。
     */
    private void recordUsage(String requestId, Long userId,
                             org.springframework.ai.chat.model.ChatResponse response) {
        try {
            org.springframework.ai.chat.metadata.Usage usage = response.getMetadata().getUsage();
            int promptTokens = usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
            int completionTokens = usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();
            int totalTokens = usage.getTotalTokens() == null
                    ? promptTokens + completionTokens : usage.getTotalTokens();
            java.math.BigDecimal cost = java.math.BigDecimal.valueOf(promptTokens / 1000.0)
                    .multiply(promptPricePer1k)
                    .add(java.math.BigDecimal.valueOf(completionTokens / 1000.0)
                            .multiply(completionPricePer1k))
                    .setScale(8, java.math.RoundingMode.HALF_UP);
            repository.insertTokenUsage("call_" + UUID.randomUUID().toString().replace("-", ""),
                    requestId, userId, "openai", modelName, promptTokens, completionTokens,
                    totalTokens, cost);
        } catch (Exception ex) {
            log.debug("Token 用量记录失败 requestId={}", requestId, ex);
        }
    }

    private void appendUserMessage(String conversationId, String content) {
        repository.insertMessage("msg_" + UUID.randomUUID().toString().replace("-", ""),
                conversationId, "USER", content, "TEXT", null, 0,
                repository.nextSequence(conversationId));
    }

    private void appendAssistantMessage(String conversationId, String content) {
        repository.insertMessage("msg_" + UUID.randomUUID().toString().replace("-", ""),
                conversationId, "ASSISTANT", content == null ? "" : content, "TEXT", null, 0,
                repository.nextSequence(conversationId));
    }

    private String newRequestId() {
        return "req_" + UUID.randomUUID().toString().replace("-", "");
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
