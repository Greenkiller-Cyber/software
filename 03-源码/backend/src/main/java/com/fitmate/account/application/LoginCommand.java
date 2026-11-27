package com.fitmate.account.application;

/**
 * 登录入参。
 */
public record LoginCommand(String phone, String password) {
}