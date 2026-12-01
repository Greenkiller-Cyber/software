package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 训练日 Mapper。
 */
@Mapper
public interface PlanDayMapper extends BaseMapper<PlanDayDO> {
}