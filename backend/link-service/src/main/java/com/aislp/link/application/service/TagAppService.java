package com.aislp.link.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.link.infrastructure.persistence.entity.SlLinkTag;
import com.aislp.link.infrastructure.persistence.mapper.SlLinkTagMapper;
import com.aislp.link.interfaces.dto.LinkDtos.TagRequest;
import com.aislp.link.interfaces.dto.LinkDtos.TagView;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TagAppService {

    private final SlLinkTagMapper tagMapper;

    public List<TagView> list(Long userId) {
        return tagMapper.selectList(new LambdaQueryWrapper<SlLinkTag>()
                        .eq(SlLinkTag::getUserId, userId).orderByAsc(SlLinkTag::getId))
                .stream().map(t -> new TagView(t.getId(), t.getTagName())).toList();
    }

    @Transactional
    public TagView create(Long userId, TagRequest request) {
        SlLinkTag tag = new SlLinkTag();
        tag.setUserId(userId);
        tag.setTagName(request.tagName().trim());
        try {
            tagMapper.insert(tag);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.RESOURCE_CONFLICT, "标签已存在");
        }
        return new TagView(tag.getId(), tag.getTagName());
    }

    @Transactional
    public TagView rename(Long userId, Long tagId, TagRequest request) {
        SlLinkTag tag = requireOwned(userId, tagId);
        tag.setTagName(request.tagName().trim());
        tagMapper.updateById(tag);
        return new TagView(tag.getId(), tag.getTagName());
    }

    @Transactional
    public void delete(Long userId, Long tagId) {
        requireOwned(userId, tagId);
        tagMapper.deleteById(tagId);
    }

    private SlLinkTag requireOwned(Long userId, Long tagId) {
        SlLinkTag tag = tagMapper.selectById(tagId);
        if (tag == null) {
            throw new BizException(ErrorCode.TAG_NOT_FOUND, "标签不存在");
        }
        if (!tag.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该标签");
        }
        return tag;
    }
}
