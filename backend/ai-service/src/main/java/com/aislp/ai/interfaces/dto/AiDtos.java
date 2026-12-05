package com.aislp.ai.interfaces.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public final class AiDtos {

    private AiDtos() {
    }

    public record CreateConversationRequest(@Size(max = 128) String title) {
    }

    public record ConversationView(String conversationId, String title, String status, String updatedAt) {
    }

    public record MessageView(String messageId, String role, String content, String createdAt) {
    }

    public record ConversationDetail(ConversationView conversation, List<MessageView> messages) {
    }

    public record SendMessageRequest(@NotBlank @Size(max = 4000) String content) {
    }

    public record ChatRequest(String conversationId, @NotBlank @Size(max = 4000) String content) {
    }

    public record ChatResponse(String conversationId, String answer, String model) {
    }

    public record SuggestionRequest(@NotBlank @Size(max = 2048) String url,
                                    @Size(max = 512) String hint) {
    }

    public record SuggestionResponse(String suggestionId, String title, String description,
                                     String originalUrl, List<String> tags, String expiresAt) {
    }

    public record ConfirmRequest(@NotBlank String suggestionId, boolean confirmed) {
    }

    public record ConfirmResponse(boolean created, Long linkId, String shortCode, String shortUrl) {
    }

    public record AnalyticsQueryRequest(@NotBlank String question, LocalDate startDate, LocalDate endDate) {
    }

    public record AnalyticsQueryResponse(String answer, Object facts) {
    }

    public record ReportRequest(@NotBlank String reportType, LocalDate startDate, LocalDate endDate) {
    }

    public record ReportView(String reportId, String reportType, String title, String content,
                             String status, String createdAt) {
    }
}
