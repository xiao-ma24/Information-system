package com.ustb.logistics.module.file;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传：保存到 uploads/yyyyMM/ 下，并写入 lg_file_index。
 * 返回 file_id 供投诉证据、公告正文等业务引用。
 */
@RestController
@RequestMapping("/api/files")
public class FileController {

    private static final Set<String> ALLOWED = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "pdf", "txt", "md",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx", "zip");

    private final JdbcTemplate jdbc;
    private final AccessService access;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    public FileController(JdbcTemplate jdbc, AccessService access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @PostMapping("/upload")
    public ApiResult<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        CurrentUser user = access.current();
        if (file == null || file.isEmpty()) throw new BizException("请选择文件");
        if (file.getSize() > 20L * 1024 * 1024) throw new BizException("文件不能超过 20MB");
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED.contains(ext)) throw new BizException("不支持的文件类型：" + ext);
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String stored = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = Path.of(uploadDir, month, stored).toAbsolutePath();
        String urlPath = "/uploads/" + month + "/" + stored;
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target.toFile());
            GeneratedKeyHolder keys = new GeneratedKeyHolder();
            jdbc.update(connection -> {
                var statement = connection.prepareStatement("""
                        INSERT INTO lg_file_index (file_name, file_path, file_type, file_size, uploader_id)
                        VALUES (?, ?, ?, ?, ?)
                        """, Statement.RETURN_GENERATED_KEYS);
                statement.setString(1, original);
                statement.setString(2, urlPath);
                statement.setString(3, ext);
                statement.setLong(4, file.getSize());
                statement.setLong(5, user.personId());
                return statement;
            }, keys);
            long id = keys.getKey().longValue();
            return ApiResult.ok(Map.of(
                    "file_id", id, "file_name", original, "file_path", urlPath, "file_type", ext));
        } catch (Exception e) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw new BizException("文件上传失败：" + e.getMessage());
        }
    }
}
