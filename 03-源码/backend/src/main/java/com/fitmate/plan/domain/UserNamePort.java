package com.fitmate.plan.domain;

/**
 * 用户昵称查询端口。
 *
 * <p>模板列表要显示"这套计划是谁出的"—— 教练的名字是建立信任的关键信息，
 * 只给 ownerId 等于让会员面对一串数字。但 plan 模块不该直接依赖 account 模块的仓储
 * （跨模块耦合 + 领域层禁依赖），所以在这里定义一个小端口，由 infrastructure 实现。
 */
public interface UserNamePort {

    String nicknameOf(Long userId);
}