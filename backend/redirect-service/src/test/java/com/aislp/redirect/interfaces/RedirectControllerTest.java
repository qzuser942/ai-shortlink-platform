package com.aislp.redirect.interfaces;

import com.aislp.core.api.Result;
import com.aislp.redirect.application.RedirectCacheService;
import com.aislp.redirect.application.RedirectCacheService.CachedLink;
import com.aislp.redirect.application.VisitEventPublisher;
import com.aislp.redirect.infrastructure.LinkClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TC-013~015：跳转成功、短码不存在、链接过期（API 7.1 / SRS 27）。
 */
@ExtendWith(MockitoExtension.class)
class RedirectControllerTest {

    @Mock
    private RedirectCacheService cacheService;
    @Mock
    private LinkClient linkClient;
    @Mock
    private VisitEventPublisher eventPublisher;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new RedirectController(cacheService, linkClient, eventPublisher))
                .build();
    }

    @Test
    @DisplayName("TC-013 缓存命中：302 到原始地址并投递访问事件")
    void redirectFromCache() throws Exception {
        when(cacheService.isNegative("aB3xY9z")).thenReturn(false);
        when(cacheService.get("aB3xY9z")).thenReturn(Optional.of(
                new CachedLink(1L, 2L, "https://example.com/a", "ACTIVE", null, 1)));

        mockMvc.perform(get("/aB3xY9z").header("User-Agent", "JUnit"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/a"))
                .andExpect(header().string("Cache-Control", "no-store"));

        verify(eventPublisher).publish(any(), any(), anyString(), any(), any(), any());
    }

    @Test
    @DisplayName("TC-014 短码不存在：404 + X-Error-Code=LINK_NOT_FOUND")
    void shortCodeNotFound() throws Exception {
        when(cacheService.isNegative("zzzz9999")).thenReturn(false);
        when(cacheService.get("zzzz9999")).thenReturn(Optional.empty());
        when(linkClient.resolve("zzzz9999")).thenReturn(Result.ok(null));

        mockMvc.perform(get("/zzzz9999"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Error-Code", "LINK_NOT_FOUND"));

        verify(cacheService).putNegative("zzzz9999");
    }

    @Test
    @DisplayName("TC-015 链接过期：410 + X-Error-Code=LINK_EXPIRED")
    void linkExpired() throws Exception {
        when(cacheService.isNegative("exp12345")).thenReturn(false);
        when(cacheService.get("exp12345")).thenReturn(Optional.of(
                new CachedLink(1L, 2L, "https://example.com/a", "EXPIRED", null, 1)));

        mockMvc.perform(get("/exp12345"))
                .andExpect(status().isGone())
                .andExpect(header().string("X-Error-Code", "LINK_EXPIRED"));
    }

    @Test
    @DisplayName("TC-015 短码格式非法：400")
    void invalidShortCode() throws Exception {
        mockMvc.perform(get("/ab"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TC-015 回源失败：503 + DEPENDENCY_UNAVAILABLE")
    void dependencyUnavailable() throws Exception {
        when(cacheService.isNegative("dep12345")).thenReturn(false);
        when(cacheService.get("dep12345")).thenReturn(Optional.empty());
        when(linkClient.resolve("dep12345")).thenThrow(new IllegalStateException("timeout"));

        mockMvc.perform(get("/dep12345"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("X-Error-Code", "DEPENDENCY_UNAVAILABLE"));
    }
}
