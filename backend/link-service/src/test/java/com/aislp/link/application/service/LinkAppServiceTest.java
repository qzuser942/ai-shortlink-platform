package com.aislp.link.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.link.domain.ShortCodeGenerator;
import com.aislp.link.infrastructure.persistence.entity.SlLink;
import com.aislp.link.infrastructure.persistence.entity.SlOutboxEvent;
import com.aislp.link.infrastructure.persistence.mapper.SlLinkMapper;
import com.aislp.link.infrastructure.persistence.mapper.SlLinkTagRelationMapper;
import com.aislp.link.infrastructure.persistence.mapper.SlOutboxEventMapper;
import com.aislp.link.interfaces.dto.LinkDtos.CreateLinkRequest;
import com.aislp.link.interfaces.dto.LinkDtos.LinkDetail;
import com.aislp.link.interfaces.dto.LinkDtos.UpdateLinkRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TC-008~012：创建、自定义短码冲突、乐观锁、删除、状态机（SRS 27 / API 6.1–6.4）。
 */
@ExtendWith(MockitoExtension.class)
class LinkAppServiceTest {

    @Mock
    private SlLinkMapper linkMapper;
    @Mock
    private SlLinkTagRelationMapper relationMapper;
    @Mock
    private SlOutboxEventMapper outboxMapper;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private LinkAuditService linkAuditService;

    private LinkAppService linkAppService;

    @org.junit.jupiter.api.BeforeAll
    static void initTableInfo() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(
                        new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
                SlLink.class);
    }

    @BeforeEach
    void setUp() {
        ShortCodeGenerator generator = new ShortCodeGenerator(7,
                "api,admin,internal,health,actuator,static,assets,login,register,favicon.ico");
        linkAppService = new LinkAppService(linkMapper, relationMapper, outboxMapper, generator,
                redisTemplate, new ObjectMapper(), linkAuditService);
        ReflectionTestUtils.setField(linkAppService, "baseUrl", "https://s.example.com");
        ReflectionTestUtils.setField(linkAppService, "conflictRetry", 5);
    }

    @Test
    @DisplayName("TC-008 创建成功：生成 7 位短码、同事务写 Outbox 与审计")
    void createGeneratesShortCodeAndOutbox() {
        when(linkMapper.selectByShortCode(anyString())).thenReturn(null);
        when(linkMapper.insert(any(SlLink.class))).thenAnswer(invocation -> {
            SlLink link = invocation.getArgument(0);
            link.setId(10L);
            link.setVersion(0);
            link.setCreatedAt(LocalDateTime.now());
            return 1;
        });
        when(linkMapper.selectById(10L)).thenAnswer(invocation -> {
            SlLink link = new SlLink();
            link.setId(10L);
            link.setUserId(1L);
            link.setShortCode("aB3xY9z");
            link.setOriginalUrl("https://example.com/a");
            link.setStatus("ACTIVE");
            link.setVersion(0);
            link.setDeleted(0);
            return link;
        });
        when(relationMapper.selectList(any())).thenReturn(List.of());

        LinkDetail detail = linkAppService.create(1L,
                new CreateLinkRequest("https://example.com/a", null, "标题", null, null, null, null),
                null);

        assertThat(detail.linkId()).isEqualTo(10L);
        assertThat(detail.shortCode()).hasSize(7).matches("[0-9A-Za-z]{7}");
        assertThat(detail.shortUrl()).startsWith("https://s.example.com/");
        verify(outboxMapper).insert(any(SlOutboxEvent.class));
        verify(linkAuditService).record(anyLong(), anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("TC-009 自定义短码被占用：SHORT_CODE_TAKEN")
    void createCustomCodeTaken() {
        SlLink exists = new SlLink();
        exists.setId(99L);
        when(linkMapper.selectByShortCode("taken123")).thenReturn(exists);

        assertThatThrownBy(() -> linkAppService.create(1L,
                new CreateLinkRequest("https://example.com/a", "taken123", null, null, null, null, null),
                null))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.SHORT_CODE_TAKEN);
        verify(linkMapper, never()).insert(any(SlLink.class));
    }

    @Test
    @DisplayName("TC-009 自定义短码为保留字：BUSINESS_RULE_VIOLATION")
    void createReservedCode() {
        assertThatThrownBy(() -> linkAppService.create(1L,
                new CreateLinkRequest("https://example.com/a", "admin", null, null, null, null, null),
                null))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    }

    @Test
    @DisplayName("TC-010 缺少 version：INVALID_PARAMETER（乐观锁必填）")
    void updateRequiresVersion() {
        assertThatThrownBy(() -> linkAppService.update(1L, 10L,
                new UpdateLinkRequest(null, "新标题", null, null, null, null, null)))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.INVALID_PARAMETER);
    }

    @Test
    @DisplayName("TC-010 版本冲突：更新影响行数为 0 返回 RESOURCE_CONFLICT")
    void updateVersionConflict() {
        when(linkMapper.selectById(10L)).thenReturn(activeLink());
        when(linkMapper.update(any(), any())).thenReturn(0);

        assertThatThrownBy(() -> linkAppService.update(1L, 10L,
                new UpdateLinkRequest(null, "新标题", null, null, null, null, 3)))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.RESOURCE_CONFLICT);
    }

    @Test
    @DisplayName("TC-011 删除：逻辑删除 + Outbox DELETED + 审计")
    void deleteWritesOutbox() {
        when(linkMapper.selectById(10L)).thenReturn(activeLink());

        linkAppService.delete(1L, 10L);

        verify(linkMapper).deleteById(10L);
        ArgumentCaptor<SlOutboxEvent> captor = ArgumentCaptor.forClass(SlOutboxEvent.class);
        verify(outboxMapper).insert(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo("LinkChanged");
        assertThat(captor.getValue().getPayload()).contains("DELETED");
    }

    @Test
    @DisplayName("TC-012 封禁链接不可被用户启用：BUSINESS_RULE_VIOLATION")
    void enableBlockedLinkRejected() {
        SlLink blocked = activeLink();
        blocked.setStatus("BLOCKED");
        when(linkMapper.selectById(10L)).thenReturn(blocked);

        assertThatThrownBy(() -> linkAppService.changeStatus(1L, 10L, "ACTIVE"))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
    }

    private SlLink activeLink() {
        SlLink link = new SlLink();
        link.setId(10L);
        link.setUserId(1L);
        link.setShortCode("aB3xY9z");
        link.setOriginalUrl("https://example.com/a");
        link.setStatus("ACTIVE");
        link.setVersion(3);
        link.setDeleted(0);
        return link;
    }
}
