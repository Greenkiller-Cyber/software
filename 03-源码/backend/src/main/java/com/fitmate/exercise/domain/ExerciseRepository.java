package com.fitmate.exercise.domain;

import java.util.List;
import java.util.Optional;

/**
 * 动作库仓储接口（领域层定义的端口）。实现位于 infrastructure 层，
 * 依赖方向为 infrastructure → domain，符合 §3.3 的规则 R-04 反向约束。
 *
 * <p>写操作只面向管理端：动作是"字典数据"，一旦被模板/计划引用，
 * 改名字会让历史计划对不上，所以删除一律走停用（status=0）而不是物理删除。
 */
public interface ExerciseRepository {

    /**
     * 查询启用状态的动作，条件为空表示不过滤。
     *
     * @param muscleGroup 主肌群，可为 null
     * @param equipment   所需器械，可为 null
     */
    List<Exercise> findEnabled(MuscleGroup muscleGroup, Equipment equipment);

    /** 全部动作（含停用）。管理端要能看到自己停用过的动作，否则永远无法恢复。 */
    List<Exercise> findAll(MuscleGroup muscleGroup, Equipment equipment);

    Optional<Exercise> findById(Long id);

    /** 按名称精确查（管理端重名检查；停用的也算，否则会撞 uk_name 唯一键）。 */
    Optional<Exercise> findByName(String name);

    /** 新增动作，返回带主键的实例。 */
    Exercise create(Exercise exercise);

    /** 修改动作的可编辑字段（不含状态）。 */
    void update(Exercise exercise);

    /** 停用动作（status=0）。历史数据仍能通过 id 关联到名字。 */
    void disable(Long id);

    /** 重新启用。 */
    void enable(Long id);
}