package com.fitmate.account.infrastructure.persistence;

import com.fitmate.account.domain.MemberProfile;
import com.fitmate.account.domain.MemberProfileRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * 档案仓储实现。
 *
 * <p>注册时写入的默认值刻意保守：
 * 目标暂定增肌、器械开满（保证有计划可生成）、对教练<b>不可见</b>
 * （隐私默认关闭，必须由用户显式授权 —— 与 §4.8 的"默认最小可见"一致）。
 */
@Repository
public class MemberProfileRepositoryImpl implements MemberProfileRepository {

    /** 器械位掩码：1 杠铃 / 2 哑铃 / 4 器械，默认开这三项。 */
    private static final int DEFAULT_EQUIPMENT_MASK = 1 | 2 | 4;

    private final MemberProfileMapper mapper;

    public MemberProfileRepositoryImpl(MemberProfileMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void createDefault(Long memberId) {
        MemberProfileDO d = new MemberProfileDO();
        d.setMemberId(memberId);
        d.setTrainingYears(BigDecimal.ZERO);
        d.setGoal("HYPERTROPHY");
        d.setEquipmentMask(DEFAULT_EQUIPMENT_MASK);
        d.setCoachVisibleScope("NONE");
        mapper.insert(d);
    }

    @Override
    public Optional<MemberProfile> find(Long memberId) {
        return Optional.ofNullable(mapper.selectById(memberId)).map(d -> new MemberProfile(
                d.getMemberId(), d.getHeightCm(), d.getWeightKg(), d.getTrainingYears(),
                d.getGoal(), d.getEquipmentMask(), d.getCoachVisibleScope()));
    }
}