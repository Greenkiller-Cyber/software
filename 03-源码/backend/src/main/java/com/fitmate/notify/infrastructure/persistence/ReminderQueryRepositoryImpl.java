package com.fitmate.notify.infrastructure.persistence;

import com.fitmate.notify.domain.ReminderQueryRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * 提醒查询端口的实现。
 */
@Repository
public class ReminderQueryRepositoryImpl implements ReminderQueryRepository {

    private final ReminderQueryMapper mapper;

    public ReminderQueryRepositoryImpl(ReminderQueryMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<Long> membersToRemind(LocalDate date) {
        return mapper.membersToRemind(date);
    }

    @Override
    public boolean alreadyRemindedOn(Long memberId, LocalDate date) {
        return mapper.countRemindedOn(memberId, date) > 0;
    }
}