package com.fitmate.account.domain;

/**
 * 健身者档案仓储端口。注册时创建默认档案（目标增肌、器械全开、对教练不可见）。
 */
public interface MemberProfileRepository {

    void createDefault(Long memberId);
}