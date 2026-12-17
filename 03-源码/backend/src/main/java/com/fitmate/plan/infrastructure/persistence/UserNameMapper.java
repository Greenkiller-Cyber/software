package com.fitmate.plan.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 只读 t_user 的昵称。刻意只查这一列：模板列表需要的只是"谁出的这套计划"，
 * 不要顺手把手机号、密码哈希读出来（最小权限同样是查询的原则）。
 */
@Mapper
public interface UserNameMapper {

    @Select("SELECT nickname FROM t_user WHERE id = #{id} AND deleted = 0")
    String nicknameOf(@Param("id") Long id);
}