package com.group13.postgraduate.modules.m1.service.impl;

import java.util.*;
import java.util.function.Supplier;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipInputStream;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.repository.*;
import com.group13.postgraduate.modules.m1.service.SupervisorService;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@Profile("auth-mysql & cloud-mysql")
public class SupervisorServiceImpl implements SupervisorService {
    private final SupervisorRepository profiles;
    private final SupervisorSelectionRepository selections;
    private final SupervisorIdentityDirectory identities;
    private final CurrentUserService users;
    public SupervisorServiceImpl(SupervisorRepository profiles, SupervisorSelectionRepository selections,
            SupervisorIdentityDirectory identities, CurrentUserService users) {
        this.profiles = profiles; this.selections = selections; this.identities = identities; this.users = users;
    }
    public SupervisorSearchResponse search(SupervisorSearchRequest query) {
        return read(() -> {
            requireBrowse();
            if (query.page() < 1 || query.page() > 100000 || query.pageSize() < 1 || query.pageSize() > 50)
                throw invalid("页码须为1至100000，每页条数须为1至50");
            return profiles.search(new SupervisorSearchRequest(clean(query.keyword(), 80), clean(query.department(), 100),
                    clean(query.major(), 100), clean(query.title(), 40), query.page(), query.pageSize()));
        });
    }
    public SupervisorFilters filters() { return read(() -> { requireBrowse(); return profiles.filters(); }); }
    public SupervisorProfile find(String teacherId) {
        return read(() -> {
            var user = users.current();
            if (user.role() == Role.TEACHER) throw ApiException.forbidden();
            if (user.role() == Role.ADMIN) requireAdmin();
            else {
                var own = currentTeacher(user.businessId());
                if (own.isPresent() && !own.get().equals(teacherId)) throw ApiException.forbidden();
            }
            return profiles.findPublished(clean(teacherId, 80)).orElseThrow(ApiException::notFound);
        });
    }
    public StudentSupervisorState mine() {
        return read(() -> {
            var user = requireRole(Role.STUDENT);
            var teacher = currentTeacher(user.businessId());
            return new StudentSupervisorState(teacher.isPresent(), teacher.orElse(null),
                    teacher.flatMap(profiles::findPublished).orElse(null), selections.studentApplications(user.businessId()));
        });
    }
    public List<SupervisorApplication> applications() {
        return read(() -> selections.teacherApplications(requireRole(Role.TEACHER).businessId()));
    }
    public SupervisorApplication apply(SupervisorApplicationRequest request, MultipartFile resume) {
        return read(() -> {
            var user = requireRole(Role.STUDENT);
            if (currentTeacher(user.businessId()).isPresent()) throw conflict("已有导师，不能重新选择");
            var student = identities.student(user.businessId()).orElseThrow(ApiException::forbidden);
            String teacherId = clean(request.teacherId(), 80);
            var teacher = profiles.findPublished(teacherId).orElseThrow(ApiException::notFound);
            if (!identities.teacherEnabled(teacherId)) throw conflict("该导师暂不接受申请，请选择其他导师");
            var file = readResume(resume);
            return selections.apply(student, teacher, file.metadata(), file.bytes());
        });
    }
    public Download resume(String applicationId) {
        return read(() -> {
            var user = users.current();
            var application = selections.find(clean(applicationId, 32));
            if (!((user.role() == Role.STUDENT && user.businessId().equals(application.studentId()))
                    || (user.role() == Role.TEACHER && user.businessId().equals(application.teacherId()))))
                throw ApiException.forbidden();
            if (application.resume() == null) throw ApiException.notFound();
            return new Download(application.resume(), selections.resume(application.applicationId()));
        });
    }
    private Download readResume(MultipartFile file) {
        if (file == null || file.isEmpty()) throw invalid("请上传个人简历");
        if (file.getSize() > 5 * 1024 * 1024) throw invalid("简历不能超过5MB");
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_");
        if (name.isBlank() || name.length() > 180) throw invalid("简历文件名须为1至180个字符");
        byte[] bytes;
        try { bytes = file.getBytes(); }
        catch (IOException e) { throw invalid("简历读取失败，请重新选择文件"); }
        String lower = name.toLowerCase(Locale.ROOT), type;
        if (lower.endsWith(".pdf") && bytes.length >= 5
                && Arrays.equals(Arrays.copyOf(bytes, 5), "%PDF-".getBytes(StandardCharsets.US_ASCII)))
            type = "application/pdf";
        else if (lower.endsWith(".docx") && isDocx(bytes))
            type = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        else throw invalid("请上传PDF或Word（.docx）简历，文件内容须与扩展名一致");
        return new Download(new SupervisorResume(name, type, bytes.length), bytes);
    }
    private boolean isDocx(byte[] bytes) {
        // 只检查文档包结构；限制解压量，不将附件解压到服务器文件系统。
        boolean contentTypes = false, document = false;
        int entries = 0, total = 0;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (++entries > 2000 || entry.getName().equalsIgnoreCase("word/vbaProject.bin")) return false;
                var content = entry.getName().equals("[Content_Types].xml") ? new ByteArrayOutputStream() : null;
                byte[] buffer = new byte[8192]; int count;
                while ((count = zip.read(buffer)) != -1) {
                    total += count;
                    if (total > 20 * 1024 * 1024) return false;
                    if (content != null) content.write(buffer, 0, count);
                }
                if (content != null) {
                    String types = content.toString(StandardCharsets.UTF_8);
                    if (types.contains("macroEnabled")) return false;
                    contentTypes = types.contains("application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml");
                }
                if (entry.getName().equals("word/document.xml")) document = true;
            }
            return contentTypes && document;
        } catch (IOException e) { return false; }
    }
    public SupervisorApplication review(String applicationId, SupervisorDecisionRequest request) {
        return read(() -> {
            var teacher = requireRole(Role.TEACHER);
            // 确认前仅可读取选取本人的申请资料，不开放学生全部业务记录。
            var application = selections.teacherApplications(teacher.businessId()).stream()
                    .filter(a -> a.applicationId().equals(applicationId)).findFirst().orElseThrow(ApiException::notFound);
            if (currentTeacher(application.studentId()).isPresent()) throw conflict("该学生已有导师或申请已处理，请刷新列表");
            String opinion = clean(request.opinion(), 1000);
            if (!request.approved() && opinion.isBlank()) throw invalid("请填写拒绝原因");
            return selections.review(applicationId, teacher.businessId(), request.approved(),
                    opinion.isBlank() ? "同意担任导师" : opinion);
        });
    }
    public List<SupervisorStudent> students(String teacherId) {
        return read(() -> {
            var admin = requireAdmin();
            profiles.findPublished(clean(teacherId, 80)).orElseThrow(ApiException::notFound);
            return identities.managedStudents(admin).stream()
                    .filter(s -> currentTeacher(s.studentId()).filter(teacherId::equals).isPresent()).toList();
        });
    }
    public List<SupervisorStudent> myStudents() {
        return read(() -> {
            var teacher = requireRole(Role.TEACHER);
            return identities.students().stream()
                    .filter(s -> currentTeacher(s.studentId()).filter(teacher.businessId()::equals).isPresent()).toList();
        });
    }
    private Optional<String> currentTeacher(String studentId) {
        var confirmed = selections.findForStudent(studentId);
        return confirmed.isPresent() ? confirmed : identities.legacyTeacher(studentId);
    }
    private void requireBrowse() {
        var user = users.current();
        if (user.role() == Role.TEACHER) throw ApiException.forbidden();
        if (user.role() == Role.ADMIN) requireAdmin();
        else if (currentTeacher(user.businessId()).isPresent()) throw ApiException.forbidden();
    }
    private CurrentUser requireRole(Role role) {
        var user = users.current(); if (user.role() != role) throw ApiException.forbidden(); return user;
    }
    private CurrentUser requireAdmin() {
        var admin = requireRole(Role.ADMIN);
        if (admin.managementScopes().stream().noneMatch(s -> s.module() == BusinessModule.M1)) throw ApiException.forbidden();
        return admin;
    }
    private String clean(String value, int length) {
        String text = value == null ? "" : value.strip();
        if (text.length() > length) throw invalid("输入内容过长，请缩短后重试");
        return text;
    }
    private ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message); }
    private ApiException conflict(String message) { return new ApiException(HttpStatus.CONFLICT, "SUPERVISOR_APPLICATION_CONFLICT", message); }
    private <T> T read(Supplier<T> action) {
        try { return action.get(); }
        catch (DataAccessException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SUPERVISOR_STORE_UNAVAILABLE", "导师信息暂时无法读取，请稍后重试");
        }
    }
}
