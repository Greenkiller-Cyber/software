package com.fitmate.stats.controller;

import com.fitmate.common.Result;
import com.fitmate.stats.application.StatsQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 统计接口。当前只返回"自己的"数据；教练看学员数据需走授权校验（第 10 周接入）。
 */
@RestController
@RequestMapping("/api/v1/stats")
public class StatsController {

    private final StatsQueryService statsQueryService;

    public StatsController(StatsQueryService statsQueryService) {
        this.statsQueryService = statsQueryService;
    }

    /**
     * 容量曲线：返回区间内每天的总容量与总组数。
     *
     * @param from 起始日期，含；格式 yyyy-MM-dd
     * @param to   结束日期，含；与 from 的跨度不得超过 365 天
     */
    @GetMapping("/tonnage")
    public Result<StatsQueryService.TonnageSeries> tonnage(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(statsQueryService.tonnage(userId, from, to));
    }
}