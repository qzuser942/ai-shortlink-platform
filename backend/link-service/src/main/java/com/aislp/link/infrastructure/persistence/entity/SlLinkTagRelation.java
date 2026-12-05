package com.aislp.link.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sl_link_tag_relation")
public class SlLinkTagRelation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long linkId;
    private Long tagId;

    private LocalDateTime createdAt;
}
