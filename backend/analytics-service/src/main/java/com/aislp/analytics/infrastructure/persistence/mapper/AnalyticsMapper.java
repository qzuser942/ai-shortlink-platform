package com.aislp.analytics.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 统计读写 SQL。写入使用 INSERT IGNORE / ON DUPLICATE KEY UPDATE 保证幂等（TD 8.5）。
 */
@Mapper
public interface AnalyticsMapper {

    @Insert("""
            INSERT IGNORE INTO sl_visit_event
                (event_id, link_id, owner_user_id, event_time, visitor_hash, ip_hash,
                 referer, source_type, device_type, browser, os)
            VALUES
                (#{eventId}, #{linkId}, #{ownerUserId}, #{eventTime}, #{visitorHash}, #{ipHash},
                 #{referer}, #{sourceType}, #{deviceType}, #{browser}, #{os})
            """)
    int insertEvent(@Param("eventId") String eventId,
                    @Param("linkId") Long linkId,
                    @Param("ownerUserId") Long ownerUserId,
                    @Param("eventTime") LocalDateTime eventTime,
                    @Param("visitorHash") String visitorHash,
                    @Param("ipHash") String ipHash,
                    @Param("referer") String referer,
                    @Param("sourceType") String sourceType,
                    @Param("deviceType") String deviceType,
                    @Param("browser") String browser,
                    @Param("os") String os);

    @Insert("""
            INSERT INTO sl_visit_pv_daily (link_id, owner_user_id, stat_date, pv)
            VALUES (#{linkId}, #{ownerUserId}, #{statDate}, 1)
            ON DUPLICATE KEY UPDATE pv = pv + 1
            """)
    int upsertPv(@Param("linkId") Long linkId,
                 @Param("ownerUserId") Long ownerUserId,
                 @Param("statDate") LocalDate statDate);

    @Insert("""
            INSERT IGNORE INTO sl_visit_uv_daily (link_id, stat_date, visitor_hash)
            VALUES (#{linkId}, #{statDate}, #{visitorHash})
            """)
    int insertUv(@Param("linkId") Long linkId,
                 @Param("statDate") LocalDate statDate,
                 @Param("visitorHash") String visitorHash);

    @Insert("""
            INSERT INTO sl_visit_source_daily
                (link_id, owner_user_id, stat_date, source_type, source_domain, pv, uv)
            VALUES
                (#{linkId}, #{ownerUserId}, #{statDate}, #{sourceType}, #{sourceDomain}, 1, #{uvDelta})
            ON DUPLICATE KEY UPDATE pv = pv + 1, uv = uv + #{uvDelta}
            """)
    int upsertSource(@Param("linkId") Long linkId,
                     @Param("ownerUserId") Long ownerUserId,
                     @Param("statDate") LocalDate statDate,
                     @Param("sourceType") String sourceType,
                     @Param("sourceDomain") String sourceDomain,
                     @Param("uvDelta") int uvDelta);

    @Insert("""
            INSERT INTO sl_visit_device_daily
                (link_id, owner_user_id, stat_date, device_type, browser, os, pv, uv)
            VALUES
                (#{linkId}, #{ownerUserId}, #{statDate}, #{deviceType}, #{browser}, #{os}, 1, #{uvDelta})
            ON DUPLICATE KEY UPDATE pv = pv + 1, uv = uv + #{uvDelta}
            """)
    int upsertDevice(@Param("linkId") Long linkId,
                     @Param("ownerUserId") Long ownerUserId,
                     @Param("statDate") LocalDate statDate,
                     @Param("deviceType") String deviceType,
                     @Param("browser") String browser,
                     @Param("os") String os,
                     @Param("uvDelta") int uvDelta);

    @Select("""
            SELECT COALESCE(SUM(pv), 0) AS pv, COUNT(DISTINCT link_id) AS linkCount
              FROM sl_visit_pv_daily
             WHERE owner_user_id = #{ownerUserId}
               AND stat_date BETWEEN #{start} AND #{end}
            """)
    Map<String, Object> selectOwnerPv(@Param("ownerUserId") Long ownerUserId,
                                      @Param("start") LocalDate start,
                                      @Param("end") LocalDate end);

    @Select("""
            SELECT COUNT(*) AS uv
              FROM sl_visit_uv_daily u
              JOIN sl_visit_pv_daily p ON p.link_id = u.link_id AND p.stat_date = u.stat_date
             WHERE p.owner_user_id = #{ownerUserId}
               AND u.stat_date BETWEEN #{start} AND #{end}
            """)
    Long selectOwnerUv(@Param("ownerUserId") Long ownerUserId,
                       @Param("start") LocalDate start,
                       @Param("end") LocalDate end);

    @Select("""
            SELECT stat_date AS statDate, SUM(pv) AS pv
              FROM sl_visit_pv_daily
             WHERE owner_user_id = #{ownerUserId}
               AND stat_date BETWEEN #{start} AND #{end}
             GROUP BY stat_date
             ORDER BY stat_date
            """)
    List<Map<String, Object>> selectTrendPv(@Param("ownerUserId") Long ownerUserId,
                                            @Param("start") LocalDate start,
                                            @Param("end") LocalDate end);

    @Select("""
            SELECT u.stat_date AS statDate, COUNT(*) AS uv
              FROM sl_visit_uv_daily u
              JOIN sl_visit_pv_daily p ON p.link_id = u.link_id AND p.stat_date = u.stat_date
             WHERE p.owner_user_id = #{ownerUserId}
               AND u.stat_date BETWEEN #{start} AND #{end}
             GROUP BY u.stat_date
             ORDER BY u.stat_date
            """)
    List<Map<String, Object>> selectTrendUv(@Param("ownerUserId") Long ownerUserId,
                                            @Param("start") LocalDate start,
                                            @Param("end") LocalDate end);

    @Select("""
            SELECT source_type AS dimension, SUM(pv) AS pv, SUM(uv) AS uv
              FROM sl_visit_source_daily
             WHERE owner_user_id = #{ownerUserId}
               AND stat_date BETWEEN #{start} AND #{end}
             GROUP BY source_type
             ORDER BY pv DESC
            """)
    List<Map<String, Object>> selectSource(@Param("ownerUserId") Long ownerUserId,
                                           @Param("start") LocalDate start,
                                           @Param("end") LocalDate end);

    @Select("""
            SELECT device_type AS dimension, SUM(pv) AS pv, SUM(uv) AS uv
              FROM sl_visit_device_daily
             WHERE owner_user_id = #{ownerUserId}
               AND stat_date BETWEEN #{start} AND #{end}
             GROUP BY device_type
             ORDER BY pv DESC
            """)
    List<Map<String, Object>> selectDevice(@Param("ownerUserId") Long ownerUserId,
                                           @Param("start") LocalDate start,
                                           @Param("end") LocalDate end);

    @Select("""
            SELECT stat_date AS statDate,
                   COALESCE(SUM(pv), 0) AS pv,
                   COALESCE(SUM(uv), 0) AS uv
              FROM (
                    SELECT stat_date, pv, 0 AS uv FROM sl_visit_pv_daily
                     WHERE link_id = #{linkId} AND stat_date BETWEEN #{start} AND #{end}
                    UNION ALL
                    SELECT stat_date, 0 AS pv, COUNT(*) AS uv FROM sl_visit_uv_daily
                     WHERE link_id = #{linkId} AND stat_date BETWEEN #{start} AND #{end}
                     GROUP BY stat_date
              ) t
             GROUP BY stat_date
             ORDER BY stat_date
            """)
    List<Map<String, Object>> selectLinkTrend(@Param("linkId") Long linkId,
                                              @Param("start") LocalDate start,
                                              @Param("end") LocalDate end);

    @Select("""
            SELECT COALESCE(SUM(pv), 0) AS pv
              FROM sl_visit_pv_daily
             WHERE link_id = #{linkId} AND stat_date BETWEEN #{start} AND #{end}
            """)
    BigDecimal selectLinkPv(@Param("linkId") Long linkId,
                            @Param("start") LocalDate start,
                            @Param("end") LocalDate end);

    @Select("""
            SELECT COUNT(*) FROM sl_visit_uv_daily
             WHERE link_id = #{linkId} AND stat_date BETWEEN #{start} AND #{end}
            """)
    Long selectLinkUv(@Param("linkId") Long linkId,
                      @Param("start") LocalDate start,
                      @Param("end") LocalDate end);

    @Select("""
            SELECT * FROM sl_visit_event
             WHERE link_id = #{linkId}
               AND event_time BETWEEN #{start} AND #{end}
             ORDER BY event_time DESC
             LIMIT #{offset}, #{size}
            """)
    List<Map<String, Object>> selectVisits(@Param("linkId") Long linkId,
                                           @Param("start") LocalDateTime start,
                                           @Param("end") LocalDateTime end,
                                           @Param("offset") int offset,
                                           @Param("size") int size);
}
