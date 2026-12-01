package com.fitmate.account.application;

import com.fitmate.account.domain.MemberProfile;
import com.fitmate.account.domain.MemberProfileRepository;
import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 档案读取的对外门面。
 *
 * <p>为什么要有这层：计划模块需要"目标 + 器械"，但不应该直接依赖 account 的仓储实现，
 * 也不该把 account 的领域对象传播出去。这里返回一个只读视图，把两个模块的契约压到最小 ——
 * 以后 account 加字段（身高体重变化等）不会波及 plan。
 */
@Service
public class MemberProfileQueryService {

    private final MemberProfileRepository repository;

    public MemberProfileQueryService(MemberProfileRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ProfileView require(Long memberId) {
        MemberProfile p = repository.find(memberId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "未找到健身者档案"));
        return new ProfileView(p.memberId(), p.goal(), p.equipmentMask(), p.trainingYears(),
                p.coachVisibleScope());
    }

    /**
     * @param goal              训练目标（HYPERTROPHY / FAT_LOSS / TONE / STRENGTH）
     * @param equipmentMask     器械位掩码，计划生成时用于过滤不可用动作
     * @param coachVisibleScope 对教练的默认可见范围
     */
    public record ProfileView(Long memberId, String goal, Integer equipmentMask,
                              java.math.BigDecimal trainingYears, String coachVisibleScope) {
    }
}