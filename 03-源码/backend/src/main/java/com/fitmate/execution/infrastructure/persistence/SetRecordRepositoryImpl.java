package com.fitmate.execution.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.execution.domain.SetRecord;
import com.fitmate.execution.domain.SetRecordRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class SetRecordRepositoryImpl implements SetRecordRepository {

    private final SetRecordMapper mapper;

    public SetRecordRepositoryImpl(SetRecordMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public SetRecord save(SetRecord record) {
        SetRecordDO d = new SetRecordDO();
        d.setSessionId(record.sessionId());
        d.setExerciseId(record.exerciseId());
        d.setSetIndex(record.setIndex());
        d.setWeightKg(record.weightKg());
        d.setReps(record.reps());
        d.setRpe(record.rpe());
        d.setClientToken(record.clientToken());
        d.setCreatedAt(LocalDateTime.now());
        // client_token 上有唯一索引；并发重复提交会抛 DuplicateKeyException，由应用层捕获
        mapper.insert(d);
        return toDomain(d);
    }

    @Override
    public Optional<SetRecord> findByClientToken(String clientToken) {
        SetRecordDO d = mapper.selectOne(Wrappers.<SetRecordDO>lambdaQuery()
                .eq(SetRecordDO::getClientToken, clientToken));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    private SetRecord toDomain(SetRecordDO d) {
        return new SetRecord(d.getId(), d.getSessionId(), d.getExerciseId(), d.getSetIndex(),
                d.getWeightKg(), d.getReps(), d.getRpe(), d.getClientToken());
    }
}