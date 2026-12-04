package com.fitmate.notify.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitmate.notify.domain.Notification;
import com.fitmate.notify.domain.NotificationRepository;
import com.fitmate.notify.domain.NotificationType;
import com.fitmate.notify.domain.ReminderQueryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 训练提醒（FR-25）：每天 19:00 给"有进行中计划、今天还没练"的人发一条站内信。
 *
 * <p>三个刻意的取舍：
 * <ol>
 *   <li><b>不做推送通道</b>：没有短信/微信，站内信即触达。演示时说清楚，不要假装发了推送。</li>
 *   <li><b>幂等靠通知本身</b>：当天已有 REMINDER 就跳过，任务重启或手工触发都不会重复轰炸。</li>
 *   <li><b>单条失败不影响整批</b>：一个人写库失败只记日志，继续处理下一个人。</li>
 * </ol>
 */
@Component
public class TrainingReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(TrainingReminderScheduler.class);

    private final ReminderQueryRepository reminderQueryRepository;
    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    public TrainingReminderScheduler(ReminderQueryRepository reminderQueryRepository,
                                     NotificationRepository notificationRepository,
                                     ObjectMapper objectMapper) {
        this.reminderQueryRepository = reminderQueryRepository;
        this.notificationRepository = notificationRepository;
        this.objectMapper = objectMapper;
    }

    /** 每晚 19:00。训练提醒放在晚上：早上提醒容易被忽略，太晚又赶不上当天的训练。 */
    @Scheduled(cron = "0 0 19 * * *")
    public void remindToday() {
        remindOn(LocalDate.now());
    }

    /**
     * 对指定日期发提醒，返回实际发出的条数。
     *
     * <p>抽成独立方法是为了能在测试里直接传日期，不必等定时器。
     */
    @Transactional
    public int remindOn(LocalDate date) {
        List<Long> candidates = reminderQueryRepository.membersToRemind(date);
        if (candidates.isEmpty()) {
            log.debug("{} 没有需要提醒的会员", date);
            return 0;
        }

        int sent = 0;
        for (Long memberId : candidates) {
            if (reminderQueryRepository.alreadyRemindedOn(memberId, date)) {
                continue;
            }
            try {
                notificationRepository.save(new Notification(null, memberId,
                        NotificationType.REMINDER, payload(), null, "SENT", LocalDateTime.now()));
                sent++;
            } catch (RuntimeException e) {
                log.warn("训练提醒发送失败 member={} date={}", memberId, date, e);
            }
        }
        log.info("训练提醒完成 date={} 候选={} 实发={}", date, candidates.size(), sent);
        return sent;
    }

    private String payload() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", "今天还没练");
        map.put("message", "计划里的训练日已经过了大半天，哪怕练 20 分钟也比断掉强。");
        try {
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException e) {
            log.warn("提醒载荷序列化失败，降级为纯文本", e);
            return "{\"title\":\"今天还没练\",\"message\":\"去训练页看看吧\"}";
        }
    }
}