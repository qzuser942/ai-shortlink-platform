package com.aislp.link.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sl_link")
public class SlLink {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private String shortCode;
    private String originalUrl;
    private String title;
    private String description;
    private String groupName;
    private String status;
    private LocalDateTime expireAt;

    @TableLogic
    private Integer deleted;

    private Integer version;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
