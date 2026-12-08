package com.fitmate.stats.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 徽章端口（domain 定义，infrastructure 实现）。
 *
 * <p>方法刻意"粗"：`metricOf` 一次返回四个指标，`earnedOf` 一次返回全部已得徽章。
 * 按规则逐个查库的接口看起来更"通用"，但会让"6 条规则 = 6 次查询"变成默认行为。
 */
public interface BadgeGateway {

    /** 全部徽章定义（按展示顺序：门槛低的在前）。 */
    List<Badge> all();

    /** 已获得的徽章：编码 → 获得时间。 */
    Map<String, LocalDateTime> earnedOf(Long memberId);

    /**
     * 授予徽章（幂等）。
     *
     * @return true = 本次真的写入了（首次获得）；false = 已有，未重复发
     */
    boolean award(Long memberId, Long badgeId);

    /** 判定徽章所需的四项指标。 */
    BadgeMetric metricOf(Long memberId);

    /** 最近若干个有训练记录的日期（倒序），用于在内存里算连续打卡。 */
    List<LocalDate> recentStatDates(Long memberId, int limit);
}