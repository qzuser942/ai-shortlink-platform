package com.aislp.link.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sl_risk_record")
public class SlRiskRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String riskRecordId;
    private Long linkId;
    private Long userId;
    private String originalUrlHash;
    private String riskLevel;
    private BigDecimal riskScore;
    private String riskSource;
    private String reason;
    private String evidence;
    private String reviewStatus;
    private Long reviewerId;
    private String reviewComment;
    private LocalDateTime reviewedAt;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
