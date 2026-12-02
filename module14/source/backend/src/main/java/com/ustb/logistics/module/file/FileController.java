package com.ustb.logistics.module.file;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 后勤附件上传与预览。上传文件写入存储目录，并在 lg_file_index 登记。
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
        String ext = extension(original);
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

    @GetMapping("/content")
    public ResponseEntity<Resource> content(@RequestParam(value = "path", defaultValue = "") String path) {
        access.current();
        Path target = resolveAttachment(path.strip());
        String filename = target.getFileName().toString();
        MediaType type = mediaType(extension(filename));
        ContentDisposition.Builder disposition = MediaType.APPLICATION_OCTET_STREAM.equals(type)
                ? ContentDisposition.attachment() : ContentDisposition.inline();
        return ResponseEntity.ok()
                .contentType(type)
                .headers(headers -> headers.setContentDisposition(disposition.filename(filename, StandardCharsets.UTF_8).build()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(target));
    }

    private Path resolveAttachment(String path) {
        if (!path.startsWith("/uploads/") && !path.startsWith("/files/")) {
            throw new BizException(403, "只能读取上传目录下的文件");
        }
        try {
            Path relative = Path.of(path.substring(path.indexOf('/', 1) + 1));
            if (relative.getRoot() != null || relative.startsWith("..") || !relative.equals(relative.normalize())) {
                throw new BizException(403, "非法的文件路径");
            }
            Path root = Path.of(uploadDir).toRealPath();
            Path target = root.resolve(relative).toRealPath();
            if (!target.startsWith(root)) {
                throw new BizException(403, "非法的文件路径");
            }
            if (!Files.isRegularFile(target) || !Files.isReadable(target)) {
                throw new BizException(404, "文件不存在或无法读取");
            }
            return target;
        } catch (InvalidPathException e) {
            throw new BizException(403, "非法的文件路径");
        } catch (IOException e) {
            throw new BizException(404, "文件不存在或无法读取");
        }
    }

    private static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static MediaType mediaType(String extension) {
        return switch (extension) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "webp" -> MediaType.valueOf("image/webp");
            case "txt", "md", "text", "log" -> new MediaType("text", "plain", StandardCharsets.UTF_8);
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
