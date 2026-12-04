package com.fitmate.stats.controller;

import com.fitmate.common.Result;
import com.fitmate.common.security.RequestContext;
import com.fitmate.stats.application.WeeklyReportService;
import com.fitmate.stats.application.dto.WeeklyReportVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 周报接口（IF-06）。
 *
 * <p>路径与说明书一致：`GET /api/v1/reports/weekly/{weekStart}`。
 * 只看自己的周报 —— 用户 ID 从令牌取，路径里没有 userId，越权不可表达。
 */
@RestController
@RequestMapping("/api/v1/reports")
public class WeeklyReportController {

    private final WeeklyReportService weeklyReportService;

    public WeeklyReportController(WeeklyReportService weeklyReportService) {
        this.weeklyReportService = weeklyReportService;
    }

    /**
     * 查看某周周报。weekStart 传任意一天即可，服务端归一到该周周一。
     */
    @GetMapping("/weekly/{weekStart}")
    public Result<WeeklyReportVO> weekly(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return Result.ok(WeeklyReportVO.from(
                weeklyReportService.getOrGenerate(RequestContext.currentUserId(), weekStart)));
    }
}