package com.fitmate.stats.controller;

import com.fitmate.common.Result;
import com.fitmate.common.security.RequestContext;
import com.fitmate.stats.application.BadgeService;
import com.fitmate.stats.application.dto.BadgeVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 徽章接口（FR-27）。
 *
 * <p>只读：徽章由训练结束事件自动结算，**没有"手动领取"接口**。
 * 奖励类功能一旦允许手动领取，就要处理重复领取、补领、撤销，复杂度立刻翻几倍，
 * 而收益是零 —— 用户不会因为多一个按钮更开心。
 */
@RestController
@RequestMapping("/api/v1/badges")
public class BadgeController {

    private final BadgeService badgeService;

    public BadgeController(BadgeService badgeService) {
        this.badgeService = badgeService;
    }

    /**
     * 我的徽章：全部徽章定义 + 是否获得 + 当前进度（未获得的也返回）。
     */
    @GetMapping("/mine")
    public Result<List<BadgeVO>> mine() {
        return Result.ok(badgeService.mine(RequestContext.currentUserId(), LocalDate.now()));
    }
}