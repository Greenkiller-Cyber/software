package com.fitmate.plan.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 计划 Mapper。
 */
@Mapper
public interface PlanMapper extends BaseMapper<PlanDO> {
}