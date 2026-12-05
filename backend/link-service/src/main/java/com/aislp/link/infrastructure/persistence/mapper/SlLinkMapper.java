package com.aislp.link.infrastructure.persistence.mapper;

import com.aislp.link.infrastructure.persistence.entity.SlLink;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface SlLinkMapper extends BaseMapper<SlLink> {

    /** 短码大小写敏感，依赖列级 utf8mb4_0900_bin。 */
    @Select("SELECT * FROM sl_link WHERE short_code = #{shortCode} AND deleted = 0 LIMIT 1")
    SlLink selectByShortCode(@Param("shortCode") String shortCode);
}
