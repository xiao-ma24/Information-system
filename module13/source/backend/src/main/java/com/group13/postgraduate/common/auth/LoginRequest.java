package com.group13.postgraduate.common.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "请输入账号") @Size(max = 80, message = "账号长度不能超过80个字符") String username,
        @NotBlank(message = "请输入密码") @Size(max = 72, message = "密码长度不能超过72个字符") String password) {}
