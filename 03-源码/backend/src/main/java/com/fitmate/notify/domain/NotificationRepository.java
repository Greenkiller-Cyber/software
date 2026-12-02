package com.fitmate.notify.domain;

import java.util.List;
import java.util.Optional;

/**
 * 通知仓储端口。
 */
public interface NotificationRepository {

    Notification save(Notification notification);

    Optional<Notification> findById(Long id);

    /**
     * 按接收人查通知，未读优先、再按时间倒序。
     *
     * @param unreadOnly 只看未读
     * @param limit      上限（服务层已裁剪到 1–100）
     */
    List<Notification> listByUser(Long userId, boolean unreadOnly, int limit);

    int countUnread(Long userId);

    /** @return 是否真的更新了一行（不存在或非本人时为 false） */
    boolean markRead(Long userId, Long id);

    int markAllRead(Long userId);
}