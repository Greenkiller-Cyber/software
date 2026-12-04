package com.fitmate.admin.infrastructure.persistence;

import com.fitmate.admin.domain.AdminOverview;
import com.fitmate.admin.domain.AdminOverviewRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;

/**
 * 运营看板仓储实现。空结果兜底为 0，避免前端拿到 null 显示空白。
 */
@Repository
public class AdminOverviewRepositoryImpl implements AdminOverviewRepository {

    private final AdminOverviewMapper mapper;

    public AdminOverviewRepositoryImpl(AdminOverviewMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public AdminOverview load() {
        AdminOverviewView v = mapper.load();
        if (v == null) {
            return new AdminOverview(0, 0, 0, 0, 0, 0, BigDecimal.ZERO, 0);
        }
        return new AdminOverview(nz(v.getMemberCount()), nz(v.getCoachCount()),
                nz(v.getPendingAuditCount()), nz(v.getPublishedTemplates()),
                nz(v.getTotalSessions()), nz(v.getTotalSets()),
                v.getTotalTonnage() == null ? BigDecimal.ZERO : v.getTotalTonnage(),
                nz(v.getNotificationCount()));
    }

    private long nz(Long value) {
        return value == null ? 0L : value;
    }
}