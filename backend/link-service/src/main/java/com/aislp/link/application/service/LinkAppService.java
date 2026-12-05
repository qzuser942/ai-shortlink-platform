package com.aislp.link.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.PageResult;
import com.aislp.link.domain.ShortCodeGenerator;
import com.aislp.link.infrastructure.persistence.entity.SlLink;
import com.aislp.link.infrastructure.persistence.entity.SlLinkTagRelation;
import com.aislp.link.infrastructure.persistence.entity.SlOutboxEvent;
import com.aislp.link.infrastructure.persistence.mapper.SlLinkMapper;
import com.aislp.link.infrastructure.persistence.mapper.SlLinkTagRelationMapper;
import com.aislp.link.infrastructure.persistence.mapper.SlOutboxEventMapper;
import com.aislp.link.interfaces.dto.LinkDtos.CreateLinkRequest;
import com.aislp.link.interfaces.dto.LinkDtos.LinkDetail;
import com.aislp.link.interfaces.dto.LinkDtos.LinkSummary;
import com.aislp.link.interfaces.dto.LinkDtos.ResolveResponse;
import com.aislp.link.interfaces.dto.LinkDtos.UpdateLinkRequest;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 短链接核心用例（API 6.1–6.4、SAD 4.3、DDD 第六章）：
 * 短码生成/冲突重试、乐观锁、逻辑删除、状态机、Outbox 同事务写入、幂等键。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LinkAppService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DISABLED = "DISABLED";
    private static final String STATUS_BLOCKED = "BLOCKED";
    private static final String STATUS_EXPIRED = "EXPIRED";
    private static final String IDEMPOTENCY_PREFIX = "sl:idem:link:";

    private final SlLinkMapper linkMapper;
    private final SlLinkTagRelationMapper relationMapper;
    private final SlOutboxEventMapper outboxMapper;
    private final ShortCodeGenerator shortCodeGenerator;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final LinkAuditService linkAuditService;

    @Value("${app.redirect.base-url:https://s.example.com}")
    private String baseUrl;

    @Value("${app.shortcode.conflict-retry:5}")
    private int conflictRetry;

    @Transactional
    public LinkDetail create(Long userId, CreateLinkRequest request, String idempotencyKey) {
        String idemKey = idempotencyKey == null ? null : IDEMPOTENCY_PREFIX + userId + ":" + idempotencyKey;
        if (idemKey != null) {
            String cached = redisTemplate.opsForValue().get(idemKey);
            if (StringUtils.hasText(cached)) {
                return detail(userId, Long.valueOf(cached));
            }
        }

        SlLink link = new SlLink();
        link.setUserId(userId);
        link.setOriginalUrl(request.originalUrl());
        link.setTitle(request.title());
        link.setDescription(request.description());
        link.setGroupName(request.groupName());
        link.setExpireAt(request.expireAt());
        link.setStatus(STATUS_ACTIVE);
        link.setDeleted(0);
        link.setVersion(0);
        link.setShortCode(resolveShortCode(request.customCode()));

        try {
            linkMapper.insert(link);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.SHORT_CODE_TAKEN, "短码已被占用");
        }

        bindTags(link.getId(), userId, request.tagIds());
        writeOutbox(link, "CREATED");
        linkAuditService.record(userId, link.getId(), "LINK_CREATE", link.getShortCode());

        if (idemKey != null) {
            redisTemplate.opsForValue().set(idemKey, String.valueOf(link.getId()), Duration.ofHours(24));
        }
        return detail(userId, link.getId());
    }

    public PageResult<LinkSummary> list(Long userId, int page, int size, String status,
                                        String groupName, String keyword) {
        LambdaQueryWrapper<SlLink> wrapper = new LambdaQueryWrapper<SlLink>()
                .eq(SlLink::getUserId, userId)
                .eq(StringUtils.hasText(status), SlLink::getStatus, status)
                .eq(StringUtils.hasText(groupName), SlLink::getGroupName, groupName)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(SlLink::getShortCode, keyword)
                        .or().like(SlLink::getOriginalUrl, keyword)
                        .or().like(SlLink::getTitle, keyword))
                .orderByDesc(SlLink::getId);
        Page<SlLink> result = linkMapper.selectPage(new Page<>(page, size), wrapper);
        List<LinkSummary> records = result.getRecords().stream().map(this::toSummary).toList();
        return PageResult.of(records, page, size, result.getTotal());
    }

    public LinkDetail detail(Long userId, Long linkId) {
        SlLink link = requireOwned(userId, linkId);
        return toDetail(link);
    }

    @Transactional
    public LinkDetail update(Long userId, Long linkId, UpdateLinkRequest request) {
        if (request.version() == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "version 必填（乐观锁）");
        }
        SlLink current = requireOwned(userId, linkId);
        if (STATUS_BLOCKED.equals(current.getStatus())) {
            throw new BizException(ErrorCode.BUSINESS_RULE_VIOLATION, "封禁中的短链接不可修改");
        }

        LambdaUpdateWrapper<SlLink> update = new LambdaUpdateWrapper<SlLink>()
                .eq(SlLink::getId, linkId)
                .eq(SlLink::getVersion, request.version())
                .set(SlLink::getVersion, request.version() + 1)
                .set(SlLink::getUpdatedAt, LocalDateTime.now());
        if (StringUtils.hasText(request.originalUrl())) {
            update.set(SlLink::getOriginalUrl, request.originalUrl());
        }
        if (request.title() != null) {
            update.set(SlLink::getTitle, request.title());
        }
        if (request.description() != null) {
            update.set(SlLink::getDescription, request.description());
        }
        if (request.groupName() != null) {
            update.set(SlLink::getGroupName, request.groupName());
        }
        if (request.expireAt() != null) {
            update.set(SlLink::getExpireAt, request.expireAt());
        }
        int rows = linkMapper.update(null, update);
        if (rows == 0) {
            throw new BizException(ErrorCode.RESOURCE_CONFLICT, "版本冲突，请刷新后重试");
        }
        if (request.tagIds() != null) {
            bindTags(linkId, userId, request.tagIds());
        }
        SlLink latest = linkMapper.selectById(linkId);
        writeOutbox(latest, "UPDATED");
        linkAuditService.record(userId, linkId, "LINK_UPDATE", "version=" + latest.getVersion());
        return toDetail(latest);
    }

    @Transactional
    public void delete(Long userId, Long linkId) {
        SlLink link = requireOwned(userId, linkId);
        linkMapper.deleteById(linkId);
        writeOutbox(link, "DELETED");
        linkAuditService.record(userId, linkId, "LINK_DELETE", link.getShortCode());
    }

    @Transactional
    public void changeStatus(Long userId, Long linkId, String targetStatus) {
        SlLink link = requireOwned(userId, linkId);
        if (STATUS_BLOCKED.equals(link.getStatus())) {
            throw new BizException(ErrorCode.BUSINESS_RULE_VIOLATION, "封禁中的短链接只能由管理员解封");
        }
        if (STATUS_EXPIRED.equals(link.getStatus())) {
            throw new BizException(ErrorCode.BUSINESS_RULE_VIOLATION, "已过期短链接不可启用");
        }
        link.setStatus(targetStatus);
        linkMapper.updateById(link);
        link.setVersion(link.getVersion() + 1);
        writeOutbox(link, "STATUS_CHANGED");
        linkAuditService.record(userId, linkId,
                "ACTIVE".equals(targetStatus) ? "LINK_ENABLE" : "LINK_DISABLE", targetStatus);
    }

    public ResolveResponse resolve(String shortCode) {
        SlLink link = linkMapper.selectByShortCode(shortCode);
        if (link == null) {
            throw new BizException(ErrorCode.LINK_NOT_FOUND, "短链接不存在");
        }
        return new ResolveResponse(link.getId(), link.getUserId(), link.getOriginalUrl(),
                link.getExpireAt(), effectiveStatus(link), link.getVersion());
    }

    public PageResult<LinkSummary> adminList(int page, int size, Long userId, String keyword) {
        LambdaQueryWrapper<SlLink> wrapper = new LambdaQueryWrapper<SlLink>()
                .eq(userId != null, SlLink::getUserId, userId)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(SlLink::getShortCode, keyword)
                        .or().like(SlLink::getOriginalUrl, keyword))
                .orderByDesc(SlLink::getId);
        Page<SlLink> result = linkMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result.getRecords().stream().map(this::toSummary).toList(),
                page, size, result.getTotal());
    }

    @Transactional
    public void adminBlock(Long linkId, boolean block) {
        SlLink link = linkMapper.selectById(linkId);
        if (link == null) {
            throw new BizException(ErrorCode.LINK_NOT_FOUND, "短链接不存在");
        }
        link.setStatus(block ? STATUS_BLOCKED
                : (link.getExpireAt() != null && link.getExpireAt().isBefore(LocalDateTime.now())
                ? STATUS_EXPIRED : STATUS_ACTIVE));
        linkMapper.updateById(link);
        link.setVersion(link.getVersion() + 1);
        writeOutbox(link, "STATUS_CHANGED");
    }

    @Transactional
    public void attachTags(Long userId, Long linkId, List<Long> tagIds) {
        requireOwned(userId, linkId);
        bindTags(linkId, userId, tagIds);
    }

    public List<Long> tagIdsOf(Long linkId) {
        return relationMapper.selectList(new LambdaQueryWrapper<SlLinkTagRelation>()
                        .eq(SlLinkTagRelation::getLinkId, linkId))
                .stream().map(SlLinkTagRelation::getTagId).toList();
    }

    private SlLink requireOwned(Long userId, Long linkId) {
        SlLink link = linkMapper.selectById(linkId);
        if (link == null) {
            throw new BizException(ErrorCode.LINK_NOT_FOUND, "短链接不存在");
        }
        if (!link.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该短链接");
        }
        return link;
    }

    private String resolveShortCode(String customCode) {
        if (StringUtils.hasText(customCode)) {
            String code = shortCodeGenerator.validateCustom(customCode);
            if (linkMapper.selectByShortCode(code) != null) {
                throw new BizException(ErrorCode.SHORT_CODE_TAKEN, "短码已被占用");
            }
            return code;
        }
        for (int i = 0; i < conflictRetry; i++) {
            String code = shortCodeGenerator.generate();
            if (linkMapper.selectByShortCode(code) == null) {
                return code;
            }
        }
        throw new BizException(ErrorCode.INTERNAL_ERROR, "短码生成失败，请重试");
    }

    private void bindTags(Long linkId, Long userId, List<Long> tagIds) {
        if (tagIds == null) {
            return;
        }
        relationMapper.delete(new LambdaQueryWrapper<SlLinkTagRelation>()
                .eq(SlLinkTagRelation::getLinkId, linkId));
        for (Long tagId : tagIds) {
            SlLinkTagRelation relation = new SlLinkTagRelation();
            relation.setLinkId(linkId);
            relation.setTagId(tagId);
            relationMapper.insert(relation);
        }
    }

    private void writeOutbox(SlLink link, String changeType) {
        SlOutboxEvent event = new SlOutboxEvent();
        event.setEventId("evt_" + UUID.randomUUID().toString().replace("-", ""));
        event.setAggregateType("LINK");
        event.setAggregateId(link.getId());
        event.setEventType("LinkChanged");
        event.setStatus("PENDING");
        event.setRetryCount(0);
        event.setPayload(toJson(Map.of(
                "linkId", link.getId(),
                "shortCode", link.getShortCode(),
                "version", Math.max(1, link.getVersion()),
                "changeType", changeType)));
        outboxMapper.insert(event);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "事件序列化失败");
        }
    }

    private String effectiveStatus(SlLink link) {
        if (link.getExpireAt() != null && link.getExpireAt().isBefore(LocalDateTime.now())
                && !STATUS_BLOCKED.equals(link.getStatus())) {
            return STATUS_EXPIRED;
        }
        return link.getStatus();
    }

    private LinkSummary toSummary(SlLink link) {
        return new LinkSummary(link.getId(), link.getShortCode(), shortUrl(link.getShortCode()),
                link.getOriginalUrl(), link.getTitle(), effectiveStatus(link),
                link.getExpireAt(), link.getCreatedAt(), link.getVersion());
    }

    private LinkDetail toDetail(SlLink link) {
        return new LinkDetail(link.getId(), link.getShortCode(), shortUrl(link.getShortCode()),
                link.getOriginalUrl(), link.getTitle(), link.getDescription(), link.getGroupName(),
                effectiveStatus(link), link.getExpireAt(), tagIdsOf(link.getId()), link.getUserId(),
                link.getCreatedAt(), link.getUpdatedAt(), link.getVersion());
    }

    private String shortUrl(String shortCode) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + "/" + shortCode;
    }
}
