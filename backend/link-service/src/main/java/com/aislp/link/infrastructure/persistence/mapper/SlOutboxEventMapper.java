package com.aislp.link.infrastructure.persistence.mapper;

import com.aislp.link.infrastructure.persistence.entity.SlOutboxEvent;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface SlOutboxEventMapper extends BaseMapper<SlOutboxEvent> {

    @Select("""
            SELECT * FROM sl_outbox_event
             WHERE status = 'PENDING'
               AND (next_retry_at IS NULL OR next_retry_at <= NOW(3))
             ORDER BY id
             LIMIT #{limit}
            """)
    List<SlOutboxEvent> selectPending(@Param("limit") int limit);
}
