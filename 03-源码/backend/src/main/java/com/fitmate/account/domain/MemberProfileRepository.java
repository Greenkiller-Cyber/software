package com.fitmate.account.domain;

import java.util.Optional;

/**
 * 健身者档案仓储端口。注册时创建默认档案；计划模块需要读取目标与器械来选模板。
 */
public interface MemberProfileRepository {

    void createDefault(Long memberId);

    Optional<MemberProfile> find(Long memberId);
}