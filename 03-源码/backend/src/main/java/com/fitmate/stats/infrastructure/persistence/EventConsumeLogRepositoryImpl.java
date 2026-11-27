package com.fitmate.stats.infrastructure.persistence;

import com.fitmate.stats.domain.EventConsumeLogRepository;
import org.springframework.stereotype.Repository;

@Repository
public class EventConsumeLogRepositoryImpl implements EventConsumeLogRepository {

    private final EventConsumeLogMapper mapper;

    public EventConsumeLogRepositoryImpl(EventConsumeLogMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public boolean markConsumed(String eventId, String consumer) {
        return mapper.insertIgnore(eventId, consumer) > 0;
    }
}