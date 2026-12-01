package cn.faculty;

import static cn.faculty.Core.*;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/cases/{caseId}/attachments")
class Attachments {
    private final Core db;
    private final Cases cases;
    private final Path storage;

    Attachments(Core db, Cases cases, @Value("${faculty.storage}") String directory) {
        this.db = db;
        this.cases = cases;
        storage = Path.of(directory).toAbsolutePath().normalize();
        try { Files.createDirectories(storage); }
        catch (IOException e) { throw new IllegalStateException("Cannot prepare attachment storage", e); }
    }

    @PostMapping
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = IOException.class)
    Map<String, Object> upload(Authentication auth, @PathVariable long caseId, @RequestPart MultipartFile file) throws IOException {
        require(!file.isEmpty() && file.getSize() <= 5 * 1024 * 1024, "请上传不超过 5 MB 的文件。");
        return store(auth, caseId, file.getOriginalFilename(), file.getBytes());
    }

    Map<String, Object> store(Authentication auth, long caseId, String fileName, byte[] bytes) throws IOException {
        var access = db.access(auth.getName());
        var entry = cases.lock(caseId, access);
        if (!cases.uploadable(access, entry)) throw Problem.forbidden();
        require(bytes.length > 0 && bytes.length <= 5 * 1024 * 1024, "请上传不超过 5 MB 的文件。");
        require(db.count("SELECT COUNT(*) FROM t_attachment WHERE case_id=?", caseId) < 12, "每张单据最多上传 12 个附件。");
        String name = required(fileName, 1, 180, "文件名");
        require(name.codePoints().noneMatch(Character::isISOControl) && !name.contains("/") && !name.contains("\\"),
            "文件名不能包含路径或控制字符。");
        String mediaType = type(name, bytes);
        String digest = db.hash(bytes);
        state(db.count("SELECT COUNT(*) FROM t_attachment WHERE case_id=? AND sha256=?", caseId, digest) == 0,
            "这份材料已上传。");
        String key = UUID.randomUUID().toString();
        Path object = storage.resolve(key);
        Path temporary = Files.createTempFile(storage, "pending-", ".part");
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                try {
                    Files.deleteIfExists(temporary);
                    if (status != STATUS_COMMITTED) Files.deleteIfExists(object);
                } catch (IOException e) {
                    System.getLogger(Attachments.class.getName()).log(System.Logger.Level.WARNING, "Could not clean temporary file");
                }
            }
        });
        Files.write(temporary, bytes);
        Files.move(temporary, object, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        long id = db.insert("""
            INSERT INTO t_attachment(case_id,file_name,storage_key,sha256,scan_status,media_type,byte_size,uploaded_by)
            VALUES (?,?,?,?,'VALIDATED',?,?,?)
            """, caseId, name, key, digest, mediaType, bytes.length, auth.getName());
        db.audit(auth.getName(), "UPLOAD", "ATTACHMENT", id, db.map("case_id", caseId, "bytes", bytes.length));
        return db.map("attachment_id", id, "file_name", name, "sha256", digest, "scan_status", "VALIDATED");
    }

    @GetMapping("/{id}")
    ResponseEntity<Resource> download(Authentication auth, @PathVariable long caseId, @PathVariable long id) {
        var entry = cases.find(caseId, false);
        cases.visible(db.access(auth.getName()), entry);
        var record = db.one("""
            SELECT file_name,storage_key,byte_size FROM t_attachment
            WHERE case_id=? AND attachment_id=? AND scan_status='VALIDATED'
            """, caseId, id);
        Path path = storage.resolve(UUID.fromString(string(record, "storage_key")).toString());
        if (!Files.isRegularFile(path)) throw Problem.missing();
        db.audit(auth.getName(), "DOWNLOAD", "ATTACHMENT", id, db.map("case_id", caseId));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(string(record, "file_name"), StandardCharsets.UTF_8).build().toString())
            .header("Content-Security-Policy", "default-src 'none'; sandbox")
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .contentLength(number(record, "byte_size")).body(new FileSystemResource(path));
    }

    private String type(String filename, byte[] data) {
        String lower = filename.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".pdf") && starts(data, 0x25,0x50,0x44,0x46,0x2d)) return "application/pdf";
        if (lower.endsWith(".png") && starts(data, 137,80,78,71,13,10,26,10)) return "image/png";
        if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg")) && starts(data, 255,216,255)) return "image/jpeg";
        if (lower.endsWith(".txt")) {
            try {
                var text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data));
                if (text.codePoints().noneMatch(ch -> Character.isISOControl(ch) && ch != 9 && ch != 10 && ch != 13)) return "text/plain";
            } catch (java.nio.charset.CharacterCodingException ignored) {
                throw Problem.invalid("文本证明须使用 UTF-8。");
            }
        }
        throw Problem.invalid("请选择内容与扩展名一致的 PDF、PNG、JPG 或 UTF-8 TXT。");
    }

    private boolean starts(byte[] data, int... prefix) {
        if (data.length < prefix.length) return false;
        for (int index = 0; index < prefix.length; index++) {
            if (Byte.toUnsignedInt(data[index]) != prefix[index]) return false;
        }
        return true;
    }
}

