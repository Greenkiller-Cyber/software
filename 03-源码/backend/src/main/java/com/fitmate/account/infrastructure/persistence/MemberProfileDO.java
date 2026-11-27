package com.fitmate.account.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 健身者档案持久化对象，对应 t_member_profile（主键即用户 ID，非自增）。
 */
@Data
@TableName("t_member_profile")
public class MemberProfileDO {

    @TableId(value = "member_id", type = IdType.INPUT)
    private Long memberId;

    private BigDecimal heightCm;

    private BigDecimal weightKg;

    private BigDecimal bodyFatPct;

    private BigDecimal trainingYears;

    private String goal;

    private Integer equipmentMask;

    private String coachVisibleScope;

    @TableLogic
    private Integer deleted;
}