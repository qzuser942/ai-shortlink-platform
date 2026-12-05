package com.aislp.link.application.service;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.PageResult;
import com.aislp.link.infrastructure.persistence.entity.SlRiskRecord;
import com.aislp.link.infrastructure.persistence.mapper.SlRiskRecordMapper;
import com.aislp.link.interfaces.dto.LinkDtos.RiskReviewRequest;
import com.aislp.link.interfaces.dto.LinkDtos.RiskView;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RiskAppService {

    private static final Set<String> DECISIONS = Set.of("APPROVED", "REJECTED", "BLOCKED");

    private final SlRiskRecordMapper riskMapper;
    private final LinkAppService linkAppService;

    public PageResult<RiskView> list(int page, int size, String reviewStatus, String riskLevel) {
        LambdaQueryWrapper<SlRiskRecord> wrapper = new LambdaQueryWrapper<SlRiskRecord>()
                .eq(StringUtils.hasText(reviewStatus), SlRiskRecord::getReviewStatus, reviewStatus)
                .eq(StringUtils.hasText(riskLevel), SlRiskRecord::getRiskLevel, riskLevel)
                .orderByDesc(SlRiskRecord::getId);
        Page<SlRiskRecord> result = riskMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result.getRecords().stream().map(this::toView).toList(),
                page, size, result.getTotal());
    }

    public RiskView get(String riskRecordId) {
        SlRiskRecord record = riskMapper.selectOne(new LambdaQueryWrapper<SlRiskRecord>()
                .eq(SlRiskRecord::getRiskRecordId, riskRecordId));
        if (record == null) {
            throw new BizException(ErrorCode.RISK_NOT_FOUND, "风险记录不存在");
        }
        return toView(record);
    }

    @Transactional
    public RiskView review(Long adminId, String riskRecordId, RiskReviewRequest request) {
        if (!DECISIONS.contains(request.reviewStatus())) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "复核状态非法");
        }
        SlRiskRecord record = riskMapper.selectOne(new LambdaQueryWrapper<SlRiskRecord>()
                .eq(SlRiskRecord::getRiskRecordId, riskRecordId));
        if (record == null) {
            throw new BizException(ErrorCode.RISK_NOT_FOUND, "风险记录不存在");
        }
        if (!"PENDING".equals(record.getReviewStatus())) {
            throw new BizException(ErrorCode.BUSINESS_RULE_VIOLATION, "该风险记录已复核");
        }
        record.setReviewStatus(request.reviewStatus());
        record.setReviewComment(request.comment());
        record.setReviewerId(adminId);
        record.setReviewedAt(LocalDateTime.now());
        riskMapper.updateById(record);

        if ("BLOCKED".equals(request.reviewStatus()) && record.getLinkId() != null) {
            linkAppService.adminBlock(record.getLinkId(), true);
        }
        return toView(record);
    }

    private RiskView toView(SlRiskRecord record) {
        return new RiskView(record.getRiskRecordId(), record.getLinkId(), record.getUserId(),
                record.getRiskLevel(), record.getRiskSource(), record.getReason(),
                record.getReviewStatus(), record.getCreatedAt());
    }
}
