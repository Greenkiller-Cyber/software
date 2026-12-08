package com.fitmate.stats.domain;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

/**
 * 徽章规则表（代码里的"规则真源"）。
 *
 * <p>为什么不把阈值放进 `t_badge`：阈值是**判定逻辑**，改阈值等于改行为，应该走代码评审 + 单测；
 * 表里只存展示文案（名、条件描述、图标）。这样"规则"与"文案"各自演进，互不牵连。
 *
 * <p>为什么不做成可配置的规则表：14 周里只有 6 条规则，配置化带来的收益（运营自助改阈值）
 * 远小于成本（多一张表、多一套校验、还要处理"改了阈值已发徽章要不要回收"）。
 * 这条取舍与 ADR-004（缓存先不启用）是同一个判断标准：**没有真实需求就不抽象**。
 */
public enum BadgeRule {

    /** 第一次完成训练。 */
    FIRST_SESSION(Metric.SESSIONS, 1),

    /** 完成 10 次训练。 */
    SESSIONS_10(Metric.SESSIONS, 10),

    /** 累计容量 10 吨。 */
    TONNAGE_10T(Metric.TONNAGE, 10_000),

    /** 累计容量 50 吨。 */
    TONNAGE_50T(Metric.TONNAGE, 50_000),

    /** 连续打卡 7 天。 */
    STREAK_7(Metric.STREAK, 7),

    /** 覆盖全部 6 个肌群。 */
    MUSCLE_6(Metric.MUSCLES, 6);

    /** 规则度量的指标种类。 */
    public enum Metric {
        SESSIONS("次", "训练次数"),
        TONNAGE("kg", "累计容量"),
        STREAK("天", "连续打卡"),
        MUSCLES("个", "覆盖肌群");

        private final String unit;
        private final String label;

        Metric(String unit, String label) {
            this.unit = unit;
            this.label = label;
        }

        public String unit() {
            return unit;
        }

        public String label() {
            return label;
        }
    }

    private final Metric metric;
    private final int threshold;

    BadgeRule(Metric metric, int threshold) {
        this.metric = metric;
        this.threshold = threshold;
    }

    public Metric metric() {
        return metric;
    }

    public int threshold() {
        return threshold;
    }

    public String unit() {
        return metric.unit();
    }

    /** 当前指标值是否已达阈值。 */
    public boolean reachedBy(BadgeMetric metric) {
        return progressOf(metric).compareTo(BigDecimal.valueOf(threshold)) >= 0;
    }

    /** 当前进度（超过阈值时按阈值封顶，前端进度条不会超过 100%）。 */
    public BigDecimal progressOf(BadgeMetric m) {
        BigDecimal value = switch (metric) {
            case SESSIONS -> BigDecimal.valueOf(m.sessions());
            case TONNAGE -> m.tonnage() == null ? BigDecimal.ZERO : m.tonnage();
            case STREAK -> BigDecimal.valueOf(m.streakDays());
            case MUSCLES -> BigDecimal.valueOf(m.muscleGroups());
        };
        BigDecimal cap = BigDecimal.valueOf(threshold);
        return value.compareTo(cap) > 0 ? cap : value;
    }

    /** 文案里的目标值（连续容量类带千分位更好读）。 */
    public String thresholdText() {
        return metric == Metric.TONNAGE
                ? String.format("%,d", threshold)
                : String.valueOf(threshold);
    }

    /**
     * 按徽章编码查规则。库里存在但代码没实现的编码返回空 —— 这样"先上线文案、后上线规则"不会炸，
     * 只是该徽章永远发不出去（并在前端显示为未获得）。
     */
    public static Optional<BadgeRule> of(String code) {
        return Arrays.stream(values()).filter(r -> r.name().equals(code)).findFirst();
    }
}