package com.fitmate.account.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户持久化对象，对应 t_user。
 */
@Data
@TableName("t_user")
public class UserDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String nickname;

    private String phoneCipher;

    private String phoneHash;

    private String passwordHash;

    private String role;

    /** 1 正常 / 0 禁用 / 2 注销待清理 */
    private Integer status;

    private LocalDateTime lastLoginAt;

    @TableLogic
    private Integer deleted;
}