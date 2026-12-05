package com.aislp.link.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sl_link_audit_log")
public class SlLinkAuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long operatorId;
    private Long linkId;
    private String operationType;
    private String beforeData;
    private String afterData;
    private String result;
    private String traceId;

    private LocalDateTime createdAt;
}
