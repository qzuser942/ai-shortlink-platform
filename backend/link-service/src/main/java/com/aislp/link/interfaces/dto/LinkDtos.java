package com.aislp.link.interfaces.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class LinkDtos {

    private LinkDtos() {
    }

    public record CreateLinkRequest(
            @NotBlank @Size(max = 2048) @Pattern(regexp = "^https?://.+") String originalUrl,
            @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9]{3,15}$") String customCode,
            @Size(max = 128) String title,
            @Size(max = 512) String description,
            @Size(max = 64) String groupName,
            List<Long> tagIds,
            LocalDateTime expireAt) {
    }

    public record UpdateLinkRequest(
            @Size(max = 2048) @Pattern(regexp = "^https?://.+") String originalUrl,
            @Size(max = 128) String title,
            @Size(max = 512) String description,
            @Size(max = 64) String groupName,
            List<Long> tagIds,
            LocalDateTime expireAt,
            Integer version) {
    }

    public record LinkSummary(Long linkId, String shortCode, String shortUrl, String originalUrl,
                              String title, String status, LocalDateTime expireAt,
                              LocalDateTime createdAt, Integer version) {
    }

    public record LinkDetail(Long linkId, String shortCode, String shortUrl, String originalUrl,
                             String title, String description, String groupName, String status,
                             LocalDateTime expireAt, List<Long> tagIds, Long ownerUserId,
                             LocalDateTime createdAt, LocalDateTime updatedAt, Integer version) {
    }

    public record ResolveResponse(Long linkId, Long ownerUserId, String originalUrl,
                                  LocalDateTime expireAt, String status, Integer version) {
    }

    public record TagRequest(@NotBlank @Size(min = 1, max = 32) String tagName) {
    }

    public record TagView(Long tagId, String tagName) {
    }

    public record AttachTagsRequest(List<Long> tagIds) {
    }

    public record RiskReviewRequest(@NotBlank String reviewStatus, @Size(max = 1024) String comment) {
    }

    public record RiskView(String riskRecordId, Long linkId, Long userId, String riskLevel,
                           String riskSource, String reason, String reviewStatus,
                           LocalDateTime createdAt) {
    }
}
