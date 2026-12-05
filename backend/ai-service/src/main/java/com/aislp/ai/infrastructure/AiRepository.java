package com.aislp.ai.infrastructure;

import com.aislp.ai.interfaces.dto.AiDtos.ConversationView;
import com.aislp.ai.interfaces.dto.AiDtos.MessageView;
import com.aislp.ai.interfaces.dto.AiDtos.ReportView;
import com.aislp.core.api.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * AI 域持久化（JdbcTemplate 直写，表结构由 Flyway 管理）。
 */
@Repository
@RequiredArgsConstructor
public class AiRepository {

    private final JdbcTemplate jdbcTemplate;

    public void insertConversation(String conversationId, Long userId, String title) {
        jdbcTemplate.update("""
                INSERT INTO ai_conversation (conversation_id, user_id, title, status)
                VALUES (?, ?, ?, 'ACTIVE')
                """, conversationId, userId, title);
    }

    public Optional<ConversationView> findConversation(String conversationId, Long userId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT conversation_id, title, status, updated_at
                  FROM ai_conversation
                 WHERE conversation_id = ? AND user_id = ?
                """, conversationId, userId);
        return rows.stream().findFirst().map(this::toConversation);
    }

    public PageResult<ConversationView> listConversations(Long userId, int page, int size) {
        int offset = Math.max(0, (page - 1) * size);
        List<ConversationView> rows = jdbcTemplate.queryForList("""
                SELECT conversation_id, title, status, updated_at
                  FROM ai_conversation
                 WHERE user_id = ?
                 ORDER BY id DESC
                 LIMIT ?, ?
                """, userId, offset, size).stream().map(this::toConversation).toList();
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ai_conversation WHERE user_id = ?", Long.class, userId);
        return PageResult.of(rows, page, size, total == null ? 0 : total);
    }

    public void archiveConversation(String conversationId, Long userId) {
        jdbcTemplate.update("UPDATE ai_conversation SET status = 'ARCHIVED' "
                + "WHERE conversation_id = ? AND user_id = ?", conversationId, userId);
    }

    public void insertMessage(String messageId, String conversationId, String role, String content,
                              String contentType, String suggestionId, int tokenCount, long sequence) {
        jdbcTemplate.update("""
                INSERT INTO ai_message
                    (message_id, conversation_id, role, content, content_type, suggestion_id,
                     token_count, sequence_no)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, messageId, conversationId, role, content, contentType, suggestionId,
                tokenCount, sequence);
    }

    public long nextSequence(String conversationId) {
        Long max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(sequence_no), 0) FROM ai_message WHERE conversation_id = ?",
                Long.class, conversationId);
        return (max == null ? 0 : max) + 1;
    }

    public List<MessageView> listMessages(String conversationId, int limit) {
        return jdbcTemplate.queryForList("""
                SELECT message_id, role, content, created_at
                  FROM ai_message
                 WHERE conversation_id = ?
                 ORDER BY sequence_no DESC
                 LIMIT ?
                """, conversationId, limit).stream()
                .map(row -> new MessageView(String.valueOf(row.get("message_id")),
                        String.valueOf(row.get("role")), String.valueOf(row.get("content")),
                        String.valueOf(row.get("created_at"))))
                .toList();
    }

    public void insertRequestLog(String requestId, Long userId, String conversationId,
                                 String suggestionId, String callType, String modelName,
                                 String status, long durationMs, String errorCode, String traceId) {
        jdbcTemplate.update("""
                INSERT INTO ai_request_log
                    (request_id, user_id, conversation_id, suggestion_id, call_type,
                     model_name, status, duration_ms, error_code, trace_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, requestId, userId, conversationId, suggestionId, callType,
                modelName, status, durationMs, errorCode, traceId);
    }

    public void insertPermissionSuggestionMessage(String messageId, String conversationId,
                                                  String suggestionId, String structuredJson) {
        long sequence = nextSequence(conversationId);
        jdbcTemplate.update("""
                INSERT INTO ai_message
                    (message_id, conversation_id, role, content, content_type, suggestion_id,
                     structured_content, token_count, sequence_no)
                VALUES (?, ?, 'ASSISTANT', NULL, 'LINK_SUGGESTION', ?, ?, 0, ?)
                """, messageId, conversationId, suggestionId, structuredJson, sequence);
    }

    public void insertTokenUsage(String callId, String requestId, Long userId, String provider,
                                 String modelName, int promptTokens, int completionTokens,
                                 int totalTokens, java.math.BigDecimal estimatedCost) {
        jdbcTemplate.update("""
                INSERT INTO ai_token_usage
                    (call_id, request_id, user_id, provider, model_name,
                     prompt_tokens, completion_tokens, total_tokens, estimated_cost, currency)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'USD')
                """, callId, requestId, userId, provider, modelName,
                promptTokens, completionTokens, totalTokens, estimatedCost);
    }

    public void insertReport(String reportId, Long userId, String reportType, String title,
                             String periodStart, String periodEnd, String sourceData,
                             String content, String status, String modelName) {
        jdbcTemplate.update("""
                INSERT INTO ai_report
                    (report_id, user_id, report_type, title, period_start, period_end,
                     source_data, content, status, model_name)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, reportId, userId, reportType, title, periodStart, periodEnd,
                sourceData, content, status, modelName);
    }

    public Optional<ReportView> findReport(String reportId, Long userId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT report_id, report_type, title, content, status, created_at
                  FROM ai_report
                 WHERE report_id = ? AND user_id = ?
                """, reportId, userId);
        return rows.stream().findFirst().map(row -> new ReportView(
                String.valueOf(row.get("report_id")), String.valueOf(row.get("report_type")),
                String.valueOf(row.get("title")), String.valueOf(row.get("content")),
                String.valueOf(row.get("status")), String.valueOf(row.get("created_at"))));
    }

    public PageResult<ReportView> listReports(Long userId, int page, int size) {
        int offset = Math.max(0, (page - 1) * size);
        List<ReportView> rows = jdbcTemplate.queryForList("""
                SELECT report_id, report_type, title, content, status, created_at
                  FROM ai_report
                 WHERE user_id = ?
                 ORDER BY id DESC
                 LIMIT ?, ?
                """, userId, offset, size).stream().map(row -> new ReportView(
                String.valueOf(row.get("report_id")), String.valueOf(row.get("report_type")),
                String.valueOf(row.get("title")), String.valueOf(row.get("content")),
                String.valueOf(row.get("status")), String.valueOf(row.get("created_at")))).toList();
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ai_report WHERE user_id = ?", Long.class, userId);
        return PageResult.of(rows, page, size, total == null ? 0 : total);
    }

    private ConversationView toConversation(Map<String, Object> row) {
        return new ConversationView(String.valueOf(row.get("conversation_id")),
                row.get("title") == null ? null : String.valueOf(row.get("title")),
                String.valueOf(row.get("status")), String.valueOf(row.get("updated_at")));
    }
}
