package com.fitmate.coach.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 授权 Mapper。
 */
@Mapper
public interface CoachAuthorizationMapper extends BaseMapper<CoachAuthorizationDO> {
}