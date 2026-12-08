package com.fitmate.execution.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 训练笔记 Mapper。
 */
@Mapper
public interface SessionNoteMapper extends BaseMapper<SessionNoteDO> {
}