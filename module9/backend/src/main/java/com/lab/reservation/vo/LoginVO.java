package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "登录响应")
public class LoginVO {
    @Schema(description = "访问令牌(Access Token)")
    private String accessToken;
    @Schema(description = "刷新令牌(Refresh Token)")
    private String refreshToken;
    @Schema(description = "用户信息")
    private UserVO user;
}
