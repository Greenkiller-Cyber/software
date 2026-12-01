package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 教练 Mapper。
 */
@Mapper
public interface CoachMapper extends BaseMapper<CoachDO> {
}