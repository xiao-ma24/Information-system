package com.m05.finance.auth;

public interface CurrentUserService {
    /** 未登录返回 null；Controller 不自行解析 Cookie/令牌。 */
    CurrentUser current();
}
