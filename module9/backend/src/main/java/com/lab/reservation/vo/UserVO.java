package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "用户信息")
public class UserVO {
    @Schema(description = "用户ID", example = "1")
    private Long id;
    @Schema(description = "用户名", example = "zhangsan")
    private String username;
    @Schema(description = "真实姓名", example = "张三")
    private String realName;
    @Schema(description = "邮箱", example = "zhangsan@example.com")
    private String email;
    @Schema(description = "手机号", example = "13800138000")
    private String phone;
    @Schema(description = "头像URL")
    private String avatar;
    @Schema(description = "角色(admin/teacher/student)", example = "student")
    private String role;
    @Schema(description = "院系", example = "计算机科学与技术学院")
    private String department;
    @Schema(description = "学号", example = "S20230101")
    private String studentId;
    @Schema(description = "信用积分", example = "100")
    private Integer creditScore;
    private Integer grade;
    private Boolean bookingPermission;
    @Schema(description = "账号状态(active/pending/disabled)", example = "active")
    private String status;
    @Schema(description = "创建时间", example = "2026-01-01 00:00:00")
    private String createdAt;
    @Schema(description = "权限列表")
    private List<String> permissions;
}
