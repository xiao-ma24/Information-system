package com.lab.reservation.controller;

import org.springframework.validation.annotation.Validated;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.EquipmentDTO;
import com.lab.reservation.service.EquipmentService;
import com.lab.reservation.vo.EquipmentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.io.File;
import java.io.IOException;
import java.util.*;

@Tag(name = "设备管理", description = "实验设备的增删改查、分类筛选、图片上传等接口")
@Validated
@RestController
@RequestMapping("/equipment")
@RequiredArgsConstructor
public class EquipmentController {

    private final EquipmentService equipmentService;

    @Value("${upload.path}")
    private String uploadPath;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp");

    @Operation(summary = "获取设备列表", description = "分页查询设备列表，支持关键字搜索、分类筛选、实验室筛选、状态筛选")
    @GetMapping
    public Result<PageResult<EquipmentVO>> getEquipmentList(
            @Parameter(description = "搜索关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "设备分类") @RequestParam(required = false) String category,
            @Parameter(description = "所属实验室ID") @RequestParam(required = false) Long labId,
            @Parameter(description = "设备状态") @RequestParam(required = false) String status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(500) int size) {
        return Result.success(equipmentService.getEquipmentList(keyword, category, labId,
                status, page, size));
    }

    @Operation(summary = "获取即将/已到服役年限待更换设备列表")
    @GetMapping("/due-replacements")
    public Result<List<EquipmentVO>> getDueReplacements() {
        return Result.success(equipmentService.getDueReplacements());
    }

    @Operation(summary = "获取设备详情", description = "根据设备ID获取设备详细信息")
    @GetMapping("/{id}")
    public Result<EquipmentVO> getEquipmentDetail(
            @Parameter(description = "设备ID") @PathVariable Long id) {
        return Result.success(equipmentService.getEquipmentDetail(id));
    }

    @Operation(summary = "创建设备(管理员)", description = "创建新的实验设备，需要 ADMIN 角色")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<EquipmentVO> createEquipment(
            @RequestBody @Valid EquipmentDTO.CreateRequest request) {
        return Result.success(equipmentService.createEquipment(request));
    }

    @Operation(summary = "更新设备(管理员)", description = "更新指定设备的信息，需要 ADMIN 角色")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<EquipmentVO> updateEquipment(
            @Parameter(description = "设备ID") @PathVariable Long id,
            @RequestBody @Valid EquipmentDTO.CreateRequest request) {
        return Result.success(equipmentService.updateEquipment(id, request));
    }

    @Operation(summary = "删除设备(管理员)", description = "删除指定设备，需要 ADMIN 角色")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> deleteEquipment(@Parameter(description = "设备ID") @PathVariable Long id) {
        equipmentService.deleteEquipment(id);
        return Result.success();
    }

    @Operation(summary = "上传设备图片(管理员)", description = "为指定设备上传图片文件，需要 ADMIN 角色")
    @PostMapping("/{id}/image")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Map<String, String>> uploadImage(
            @Parameter(description = "设备ID") @PathVariable Long id,
            @Parameter(description = "图片文件") @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return Result.error(400, "File is empty");
        }

        // Validate file extension
        String originalFilename = file.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
        }
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            return Result.error(400, "不支持的文件类型，仅允许 jpg/jpeg/png/gif/webp");
        }

        // Validate MIME type
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            return Result.error(400, "不支持的文件类型");
        }

        // Ensure upload directory exists
        File uploadDir = new File(uploadPath).getAbsoluteFile();
        if (!uploadDir.exists()) {
            uploadDir.mkdirs();
        }

        // Generate UUID filename to prevent path traversal
        String filename = UUID.randomUUID().toString() + extension;

        // Save file
        File dest = new File(uploadDir, filename);
        file.transferTo(dest);

        // Update equipment image
        String url = "/uploads/" + filename;
        equipmentService.uploadImage(id, url);

        Map<String, String> result = new HashMap<>();
        result.put("url", url);
        return Result.success(result);
    }
}
