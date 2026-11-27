package com.fitmate.account.application;

/**
 * 注册入参。角色固定为 MEMBER：教练需要资质审核后才能成为教练（FR-17），
 * 不能由注册接口自行声明。
 */
public record RegisterCommand(String phone, String password, String nickname) {
}