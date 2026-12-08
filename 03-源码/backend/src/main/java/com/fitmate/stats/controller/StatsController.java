package com.fitmate.stats.controller;

import com.fitmate.common.Result;
import com.fitmate.common.security.RequestContext;
import com.fitmate.stats.application.MuscleBalanceService;
import com.fitmate.stats.application.StatsQueryService;
import com.fitmate.stats.application.dto.MuscleBalanceVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 统计接口。当前只返回"自己的"数据；教练查看学员数据需要走授权校验（第 10 周，FR-19）。
 */
@RestController
@RequestMapping("/api/v1/stats")
public class StatsController {

    private final StatsQueryService statsQueryService;
    private final MuscleBalanceService muscleBalanceService;

    public StatsController(StatsQueryService statsQueryService,
                           MuscleBalanceService muscleBalanceService) {
        this.statsQueryService = statsQueryService;
        this.muscleBalanceService = muscleBalanceService;
    }

    /**
     * 容量曲线：返回区间内每天的总容量与总组数。
     *
     * @param from 起始日期，含；格式 yyyy-MM-dd
     * @param to   结束日期，含；与 from 的跨度不得超过 365 天
     */
    @GetMapping("/tonnage")
    public Result<StatsQueryService.TonnageSeries> tonnage(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(statsQueryService.tonnage(RequestContext.currentUserId(), from, to));
    }

    /**
     * 肌群平衡（FR-22）：六个肌群的组数分布与偏差提示。
     *
     * @param from 起始日期，可省略（默认近 4 周）
     * @param to   结束日期，可省略（默认今天）；跨度不得超过 180 天
     */
    @GetMapping("/muscle-balance")
    public Result<MuscleBalanceVO> muscleBalance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(muscleBalanceService.balance(RequestContext.currentUserId(), from, to));
    }
}