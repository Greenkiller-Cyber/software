package com.fitmate.account.domain;

/**
 * 角色基线。注意它只是"基线"：具体能否看某条数据，还要叠加资源归属与授权关系（§3.2 C1）。
 */
public enum Role {
    MEMBER,
    COACH,
    ADMIN
}