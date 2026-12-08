package com.fitmate.stats.infrastructure.persistence;

import com.fitmate.stats.domain.Badge;
import com.fitmate.stats.domain.BadgeGateway;
import com.fitmate.stats.domain.BadgeMetric;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 徽章端口实现：SQL 在 {@link BadgeMapper}，这里只做"行 → 值对象"的翻译。
 */
@Repository
public class BadgeGatewayImpl implements BadgeGateway {

    private final BadgeMapper mapper;

    public BadgeGatewayImpl(BadgeMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<Badge> all() {
        return mapper.findAll();
    }

    @Override
    public Map<String, LocalDateTime> earnedOf(Long memberId) {
        Map<String, LocalDateTime> earned = new LinkedHashMap<>();
        for (BadgeMapper.EarnedRow row : mapper.findEarned(memberId)) {
            earned.put(row.getCode(), row.getEarnedAt());
        }
        return earned;
    }

    @Override
    public boolean award(Long memberId, Long badgeId) {
        // INSERT IGNORE：重复时返回 0，天然幂等
        return mapper.insert(memberId, badgeId) > 0;
    }

    @Override
    public BadgeMetric metricOf(Long memberId) {
        BadgeMetricRow row = mapper.findMetric(memberId);
        if (row == null) {
            return BadgeMetric.empty();
        }
        return new BadgeMetric(
                row.getSessions() == null ? 0 : row.getSessions(),
                row.getTonnage() == null ? java.math.BigDecimal.ZERO : row.getTonnage(),
                0, // 连续天数由应用层用 recentStatDates 算
                row.getMuscleGroups() == null ? 0 : row.getMuscleGroups()
        );
    }

    @Override
    public List<LocalDate> recentStatDates(Long memberId, int limit) {
        return mapper.findRecentDates(memberId, limit).stream()
                .map(BadgeMetricRow.DateRow::getStatDate)
                .toList();
    }
}