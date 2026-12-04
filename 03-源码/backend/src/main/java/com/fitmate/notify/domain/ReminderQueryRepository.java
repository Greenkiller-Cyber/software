package com.fitmate.notify.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * 训练提醒的查询端口（只读，写路径走 {@link NotificationRepository}）。
 *
 * <p>提醒的判定条件只有两条：**有进行中的计划** 且 **今天还没练**。
 * 把这个查询单独抽成端口，是为了让"发给谁"与"怎么发"解耦 ——
 * 规则调整（比如改成"计划日当天才提醒"）只改 SQL，不动调度与文案。
 */
public interface ReminderQueryRepository {

    /**
     * 今天该被提醒的人：有 ACTIVE 计划、且当天没有已结束的训练会话。
     *
     * @param date 判定日期（按服务器时区）
     */
    List<Long> membersToRemind(LocalDate date);

    /**
     * 该用户当天是否已经收到过提醒。
     *
     * <p>定时任务可能因为重启/手工触发而重复执行，靠这条查询保证一天只提醒一次 ——
     * 不引入额外状态表，直接用通知本身做幂等依据。
     */
    boolean alreadyRemindedOn(Long memberId, LocalDate date);
}