package com.fitmate.stats.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * 周报定时任务（FR-24）：每周一 02:00 生成上一周的周报快照。
 *
 * <p>为什么放凌晨：生成要扫一周的明细，白天跑会和用户请求抢数据库。
 * 为什么只为"上周有训练记录的人"生成：给零训练的人也写快照，表会白白膨胀，
 * 而且他们下次打开页面本来就按需生成。
 *
 * <p>幂等由 `INSERT ... ON DUPLICATE KEY UPDATE` 保证，任务重跑不会产生重复行。
 */
@Component
public class WeeklyReportScheduler {

    private static final Logger log = LoggerFactory.getLogger(WeeklyReportScheduler.class);

    private final WeeklyReportService weeklyReportService;

    public WeeklyReportScheduler(WeeklyReportService weeklyReportService) {
        this.weeklyReportService = weeklyReportService;
    }

    @Scheduled(cron = "0 0 2 * * MON")
    public void generateLastWeek() {
        LocalDate lastMonday = LocalDate.now()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .minusWeeks(1);
        int count = weeklyReportService.generateForAll(lastMonday);
        log.info("周报生成完成：weekStart={}，用户数={}", lastMonday, count);
    }
}