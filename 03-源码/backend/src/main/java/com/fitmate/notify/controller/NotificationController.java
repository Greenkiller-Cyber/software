package com.fitmate.notify.controller;

import com.fitmate.common.Result;
import com.fitmate.common.security.RequestContext;
import com.fitmate.notify.application.NotificationService;
import com.fitmate.notify.application.dto.NotificationVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 消息中心接口。
 *
 * <p>路径里没有 userId：接收人恒为当前登录用户（取自 JWT）。
 * 这是"越权不可表达"的做法 —— 不是校验失败，而是压根没有可篡改的参数。
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public Result<List<NotificationVO>> list(@RequestParam(required = false) Boolean unreadOnly,
                                             @RequestParam(required = false) Integer limit) {
        return Result.ok(notificationService.list(RequestContext.currentUserId(), unreadOnly, limit));
    }

    @GetMapping("/unread-count")
    public Result<Map<String, Integer>> unreadCount() {
        return Result.ok(Map.of("count", notificationService.unreadCount(RequestContext.currentUserId())));
    }

    @PostMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(RequestContext.currentUserId(), id);
        return Result.ok(null);
    }

    @PostMapping("/read-all")
    public Result<Map<String, Integer>> markAllRead() {
        int updated = notificationService.markAllRead(RequestContext.currentUserId());
        return Result.ok(Map.of("updated", updated));
    }
}