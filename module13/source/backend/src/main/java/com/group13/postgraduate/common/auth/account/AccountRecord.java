package com.group13.postgraduate.common.auth.account;

import com.group13.postgraduate.common.auth.CurrentUser;

// 仅供服务端使用；不能直接作为接口响应（包含密码哈希）。
public record AccountRecord(String username, String passwordHash, boolean enabled,
        CurrentUser user, AccountProfile profile) {}
