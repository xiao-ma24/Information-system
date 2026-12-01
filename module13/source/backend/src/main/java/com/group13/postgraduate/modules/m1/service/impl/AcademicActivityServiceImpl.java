package com.group13.postgraduate.modules.m1.service.impl;

import java.util.List;
import java.util.function.Supplier;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.repository.*;
import com.group13.postgraduate.modules.m1.service.AcademicActivityService;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class AcademicActivityServiceImpl implements AcademicActivityService {
    private final AcademicActivityRepository records;
    private final StudentDirectory directory;
    private final AuthorizationService auth;
    public AcademicActivityServiceImpl(AcademicActivityRepository records, StudentDirectory directory, AuthorizationService auth) {
        this.records = records; this.directory = directory; this.auth = auth;
    }
    public List<StudentReference> students() {
        return directory.visibleTo(auth.requirePermission(Permission.ACADEMIC_ACTIVITY_READ));
    }
    public List<AcademicActivityResponse> list(String studentId) {
        var visible = students();
        if (studentId != null && !studentId.isBlank()) {
            var student = directory.find(studentId).orElseThrow(ApiException::forbidden);
            check(student);
            visible = visible.stream().filter(s -> s.studentId().equals(studentId)).toList();
        }
        var names = visible.stream().collect(java.util.stream.Collectors.toMap(StudentReference::studentId, StudentReference::studentName));
        // 同时检查记录的归属快照，学生转学院后不会向旧/新范围泄露不匹配的记录。
        var user = auth.requirePermission(Permission.ACADEMIC_ACTIVITY_READ);
        return business(() -> records.list(names.keySet().stream().toList())).stream()
                .filter(a -> user.role() != Role.ADMIN || user.managementScopes().contains(new ManagementScope(BusinessModule.M1, a.unitId(), a.batchId())))
                .map(a -> AcademicActivityResponse.from(a, names.get(a.studentId()))).toList();
    }
    private void check(StudentReference s) {
        auth.requireStudentRecordAccess(BusinessModule.M1, s.studentId(), s.unitId(), s.batchId());
    }
    private AcademicActivity readable(String id) {
        auth.requirePermission(Permission.ACADEMIC_ACTIVITY_READ);
        var a = business(() -> records.find(id)).orElseThrow(ApiException::notFound);
        var s = directory.find(a.studentId()).orElseThrow(ApiException::forbidden);
        check(s);
        auth.requireStudentRecordAccess(BusinessModule.M1, a.studentId(), a.unitId(), a.batchId());
        return a;
    }
    public AcademicActivityResponse find(String id) {
        var a = readable(id);
        return AcademicActivityResponse.from(a, directory.find(a.studentId()).orElseThrow(ApiException::forbidden).studentName());
    }
    private StudentReference writer() {
        var user = auth.requirePermission(Permission.ACADEMIC_ACTIVITY_WRITE);
        auth.requireRole(Role.STUDENT);
        return directory.find(user.businessId()).orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                "STUDENT_SCOPE_MISSING", "尚未配置学生学院和入学批次，请联系组长"));
    }
    public AcademicActivityResponse create(AcademicActivityRequest input) {
        var s = writer();
        return AcademicActivityResponse.from(business(() -> records.create(s, input)), s.studentName());
    }
    public AcademicActivityResponse update(String id, AcademicActivityRequest input) {
        var s = writer(); readable(id);
        if (!business(() -> records.update(id, s.studentId(), input))) throw ApiException.notFound();
        return find(id);
    }
    public void delete(String id) {
        var s = writer(); readable(id);
        if (!business(() -> records.delete(id, s.studentId()))) throw ApiException.notFound();
    }
    private <T> T business(Supplier<T> action) {
        try { return action.get(); }
        catch (DataAccessException error) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ACTIVITY_STORE_UNAVAILABLE",
                    "学术活动数据库暂时不可用，请检查云连接及M1建表脚本");
        }
    }
}
