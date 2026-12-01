package com.lab.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class AuthDTO {

    @Data
    @Schema(description = "登录请求")
    public static class LoginRequest {
        @Schema(description = "用户名", example = "zhangsan", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "用户名不能为空")
        private String username;
        @Schema(description = "密码", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "密码不能为空")
        private String password;
    }

    @Data
    @Schema(description = "注册请求")
    public static class RegisterRequest {
        @Schema(description = "用户名", example = "zhangsan", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 50)
        private String username;
        @Schema(description = "密码", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 50)
        private String password;
        @Schema(description = "真实姓名", example = "张三", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "真实姓名不能为空")
        private String realName;
        @Schema(description = "邮箱", example = "zhangsan@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "邮箱不能为空")
        @Email
        private String email;
        @Schema(description = "手机号", example = "13800138000", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "手机号不能为空")
        private String phone;
        @Schema(description = "角色(admin/teacher/student)", example = "student", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "角色不能为空")
        private String role;
        @Schema(description = "院系", example = "计算机科学与技术学院", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "院系不能为空")
        private String department;
        @Schema(description = "学号(学生角色必填)", example = "2024001001")
        private String studentId;
        @Schema(description = "学生年级(1大一 2大二 3大三 4大四 5硕士研究生 6博士研究生)", example = "3")
        private Integer grade;
    }

    @Data
    @Schema(description = "Token刷新请求")
    public static class RefreshRequest {
        @Schema(description = "Refresh Token", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "refreshToken不能为空")
        private String refreshToken;
    }
}
