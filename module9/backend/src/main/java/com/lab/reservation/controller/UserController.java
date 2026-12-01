package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.CreditService;
import com.lab.reservation.service.UserService;
import com.lab.reservation.vo.CreditRecordVO;
import com.lab.reservation.vo.UserStatsVO;
import com.lab.reservation.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Tag(name = "用户管理", description = "用户列表查询、信息修改、密码修改、信用积分管理等接口")
@Validated
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final CreditService creditService;

    @Value("${upload.path}")
    private String uploadPath;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp");

    @Operation(summary = "获取用户列表", description = "分页查询用户列表，支持关键字搜索和角色筛选")
    @GetMapping
    public Result<PageResult<UserVO>> getUserList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @Parameter(description = "搜索关键字(用户名/真实姓名)") @RequestParam(required = false) String keyword,
            @Parameter(description = "角色筛选") @RequestParam(required = false) String role) {
        return Result.success(userService.getUserList(page, size, keyword, role));
    }

    @Operation(summary = "获取个人统计", description = "获取当前登录用户的预约统计数据")
    @GetMapping("/my-stats")
    public Result<UserStatsVO> getMyStats() {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(userService.getUserStats(userId));
    }

    @Operation(summary = "获取用户详情", description = "根据用户ID获取用户详细信息")
    @GetMapping("/{id}")
    public Result<UserVO> getUser(@Parameter(description = "用户ID") @PathVariable Long id) {
        return Result.success(userService.getUser(id));
    }

    @Operation(summary = "更新用户信息(管理员)", description = "管理员更新指定用户的信息，需要 ADMIN 角色")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<UserVO> updateUser(@Parameter(description = "用户ID") @PathVariable Long id,
                                     @RequestBody UserVO params) {
        return Result.success(userService.updateUser(id, params));
    }

    @Operation(summary = "更新个人资料", description = "当前登录用户更新自己的个人资料(真实姓名、邮箱、手机号)")
    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@RequestBody Map<String, String> body) {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(userService.updateProfile(userId,
                body.get("realName"), body.get("email"), body.get("phone")));
    }

    @Operation(summary = "修改密码", description = "当前登录用户修改密码，需提供旧密码和新密码")
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        Long userId = SecurityUtil.getCurrentUserId();
        userService.changePassword(userId, body.get("oldPassword"), body.get("newPassword"));
        return Result.success();
    }

    @Operation(summary = "重置用户密码(管理员)", description = "管理员为指定用户设置新密码，需要 ADMIN 角色")
    @PutMapping("/{id}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> resetPassword(@Parameter(description = "用户ID") @PathVariable Long id,
                                      @RequestBody Map<String, Object> body) {
        Long adminId = SecurityUtil.getCurrentUserId();
        String newPassword = (String) body.get("newPassword");
        boolean temporary = Boolean.TRUE.equals(body.get("temporary"));
        userService.resetPassword(adminId, id, newPassword, temporary);
        return Result.success();
    }

    @Operation(summary = "获取信用记录", description = "分页查询指定用户的信用积分变动记录")
    @GetMapping("/{userId}/credits")
    public Result<PageResult<CreditRecordVO>> getCreditRecords(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return Result.success(creditService.getCreditRecords(userId, page, size));
    }

    @Operation(summary = "调整信用积分(管理员)", description = "管理员调整指定用户的信用积分，需要 ADMIN 角色")
    @PostMapping("/{userId}/credits")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> adjustCredit(@Parameter(description = "用户ID") @PathVariable Long userId,
                                     @RequestBody Map<String, Object> body) {
        int change = ((Number) body.get("change")).intValue();
        String reason = (String) body.get("reason");
        creditService.adjustCredit(userId, change, reason);
        return Result.success();
    }

    @Operation(summary = "上传头像", description = "当前登录用户上传头像图片")
    @PostMapping("/avatar")
    public Result<Map<String, String>> uploadAvatar(
            @Parameter(description = "头像图片文件") @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return Result.error(400, "File is empty");
        }

        String originalFilename = file.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
        }
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            return Result.error(400, "不支持的文件类型，仅允许 jpg/jpeg/png/gif/webp");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            return Result.error(400, "不支持的文件类型");
        }

        File uploadDir = new File(uploadPath).getAbsoluteFile();
        if (!uploadDir.exists()) {
            uploadDir.mkdirs();
        }

        String filename = UUID.randomUUID().toString() + extension;
        File dest = new File(uploadDir, filename);
        file.transferTo(dest);

        String url = "/uploads/" + filename;
        Long userId = SecurityUtil.getCurrentUserId();
        userService.updateAvatar(userId, url);

        Map<String, String> result = new HashMap<>();
        result.put("url", url);
        return Result.success(result);
    }
}
