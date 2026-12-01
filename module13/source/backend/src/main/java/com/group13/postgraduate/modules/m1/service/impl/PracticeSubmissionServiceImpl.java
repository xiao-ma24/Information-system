package com.group13.postgraduate.modules.m1.service.impl;

import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.repository.*;
import com.group13.postgraduate.modules.m1.service.PracticeSubmissionService;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@Profile("auth-mysql & cloud-mysql")
public class PracticeSubmissionServiceImpl implements PracticeSubmissionService {
    private final PracticeSubmissionRepository records;
    private final StudentDirectory directory;
    private final AuthorizationService auth;
    public PracticeSubmissionServiceImpl(PracticeSubmissionRepository records, StudentDirectory directory, AuthorizationService auth) {
        this.records=records; this.directory=directory; this.auth=auth;
    }
    private <T> T business(Supplier<T> work) {
        try { return work.get(); }
        catch (DataAccessException error) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"PRACTICE_STORE_UNAVAILABLE","专业实践服务暂时不可用，请稍后重试");
        }
    }
    private void scope(PracticeSubmission r) {
        var user=auth.requirePermission(Permission.PRACTICE_READ);
        var s=directory.find(r.studentId()).orElseThrow(ApiException::forbidden);
        auth.requireStudentRecordAccess(BusinessModule.M1,s.studentId(),s.unitId(),s.batchId());
        auth.requireStudentRecordAccess(BusinessModule.M1,r.studentId(),r.unitId(),r.batchId());
        if (user.role()!=Role.STUDENT && r.status().equals("DRAFT")) throw ApiException.forbidden();
    }
    public List<StudentReference> students() {
        var user = auth.requirePermission(Permission.PRACTICE_READ);
        return business(() -> directory.visibleTo(user));
    }
    private void editable(PracticeSubmission r) {
        auth.requirePermission(Permission.PRACTICE_WRITE); auth.requireRole(Role.STUDENT); scope(r);
        if (!r.editable()) conflict("当前申报正在审核或已确认，不能修改");
    }
    private PracticeSubmissionResponse response(PracticeSubmission r) {
        return new PracticeSubmissionResponse(r,directory.find(r.studentId()).orElseThrow(ApiException::forbidden).studentName(),
                records.materials(r.submissionId()),records.reviews(r.submissionId()));
    }
    public List<PracticeSubmissionResponse> list(String studentId) {
        var user=auth.requirePermission(Permission.PRACTICE_READ);
        var students=directory.visibleTo(user);
        if (studentId!=null && !studentId.isBlank()) {
            var s=directory.find(studentId).orElseThrow(ApiException::forbidden);
            auth.requireStudentRecordAccess(BusinessModule.M1,s.studentId(),s.unitId(),s.batchId());
            students=students.stream().filter(s1 -> s1.studentId().equals(studentId)).toList();
        }
        var ids=students.stream().map(StudentReference::studentId).toList();
        return business(() -> records.list(ids).stream()
                .filter(r -> user.role()==Role.STUDENT || !r.status().equals("DRAFT"))
                .filter(r -> user.role()!=Role.ADMIN || user.managementScopes().contains(new ManagementScope(BusinessModule.M1,r.unitId(),r.batchId())))
                .map(this::response).toList());
    }
    public PracticeSubmissionResponse find(String id) {
        auth.requirePermission(Permission.PRACTICE_READ);
        return business(() -> { var r=records.find(id).orElseThrow(ApiException::notFound); scope(r); return response(r); });
    }
    public PracticeSubmissionResponse create(PracticeSubmissionRequest input) {
        var user=auth.requirePermission(Permission.PRACTICE_WRITE); auth.requireRole(Role.STUDENT);
        input.validateDates();
        var s=directory.find(user.businessId()).orElseThrow(ApiException::forbidden);
        return business(() -> response(records.create(s,input)));
    }
    public PracticeSubmissionResponse update(String id, PracticeSubmissionRequest input) {
        input.validateDates();
        return business(() -> records.locked(id,r -> { editable(r); records.update(id,input); return response(records.find(id).orElseThrow()); }));
    }
    public void delete(String id) {
        business(() -> records.locked(id,r -> {
            editable(r);
            if (!r.status().equals("DRAFT")) conflict("已提交过的申报保留审核记录，不能删除");
            records.delete(id); return null;
        }));
    }
    public PracticeSubmissionResponse submit(String id) {
        return business(() -> records.locked(id,r -> {
            editable(r); r.content().validateDates();
            var kinds = records.materials(id).stream().map(PracticeMaterial::kind).toList();
            if (!kinds.containsAll(List.of("REPORT","PROOF"))) conflict("请分别上传实践报告和实践证明");
            records.transition(id,"WAIT_TEACHER");
            var actor=auth.requirePermission(Permission.PRACTICE_WRITE);
            records.review(id,actor.businessId(),actor.role().name(),"SUBMIT","提交申报");
            return response(records.find(id).orElseThrow());
        }));
    }
    public PracticeSubmissionResponse review(String id, PracticeDecisionRequest input, boolean admin) {
        var actor=auth.requirePermission(admin ? Permission.PRACTICE_CONFIRM : Permission.PRACTICE_REVIEW);
        auth.requireRole(admin ? Role.ADMIN : Role.TEACHER);
        if (!(admin ? Set.of("RETURN","PASSED","FAILED") : Set.of("RETURN","APPROVE")).contains(input.decision()))
            throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_DECISION","请选择当前办理环节允许的操作");
        return business(() -> records.locked(id,r -> {
            scope(r);
            if (!r.status().equals(admin ? "WAIT_ADMIN" : "WAIT_TEACHER")) conflict("申报状态已变化，请刷新后办理");
            String next = input.decision().equals("RETURN") ? (admin ? "ADMIN_RETURNED" : "TEACHER_RETURNED")
                    : admin ? input.decision() : "WAIT_ADMIN";
            records.transition(id,next);
            records.review(id,actor.businessId(),actor.role().name(),next,input.opinion());
            return response(records.find(id).orElseThrow());
        }));
    }
    public PracticeMaterial upload(String id, String kind, MultipartFile file) {
        // 提前校验归属；文件内容和元数据在同一业务库持久保存，重启后仍可下载。
        find(id);
        auth.requireRole(Role.STUDENT); auth.requirePermission(Permission.PRACTICE_WRITE);
        if (!Set.of("REPORT","PROOF").contains(kind)) invalid("请选择实践报告或实践证明");
        if (file.isEmpty() || file.getSize()>5*1024*1024) invalid("每份材料须为1字节至5MB");
        byte[] bytes;
        try { bytes=file.getBytes(); }
        catch (IOException e) { throw new ApiException(HttpStatus.BAD_REQUEST,"FILE_READ_ERROR","材料读取失败，请重新选择文件"); }
        String name=Optional.ofNullable(file.getOriginalFilename()).orElse("材料").replace('\\','/');
        name=name.substring(name.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]", "_");
        if (name.isBlank() || name.length()>180) invalid("文件名不能为空且不能超过180个字符");
        String lower=name.toLowerCase(Locale.ROOT), type;
        if (lower.endsWith(".pdf") && starts(bytes,new byte[]{37,80,68,70,45})) type="application/pdf";
        else if (lower.endsWith(".png") && starts(bytes,new byte[]{(byte)137,80,78,71,13,10,26,10})) type="image/png";
        else if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg")) && starts(bytes,new byte[]{(byte)255,(byte)216,(byte)255})) type="image/jpeg";
        else { invalid("请上传PDF、JPG或PNG材料，文件内容须与扩展名一致"); return null; }
        var material=new PracticeMaterial(UUID.randomUUID().toString(),id,kind,name,type,bytes.length);
        return business(() -> records.locked(id,r -> {
            editable(r);
            if (records.materials(id).size()>=5) conflict("每份申报最多上传5份材料");
            records.addMaterial(material,bytes); return material;
        }));
    }
    public void removeMaterial(String id, String materialId) {
        business(() -> records.locked(id,r -> { editable(r); records.removeMaterial(id,materialId); return null; }));
    }
    public Download download(String id, String materialId) {
        return business(() -> {
            var r=records.find(id).orElseThrow(ApiException::notFound); scope(r);
            var m=records.materials(id).stream().filter(x -> x.materialId().equals(materialId)).findFirst().orElseThrow(ApiException::notFound);
            return new Download(m,records.file(id,materialId));
        });
    }
    private static boolean starts(byte[] b, byte[] prefix) { return b.length>=prefix.length && Arrays.equals(Arrays.copyOf(b,prefix.length),prefix); }
    private static void conflict(String message) { throw new ApiException(HttpStatus.CONFLICT,"STATE_CONFLICT",message); }
    private static void invalid(String message) { throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_MATERIAL",message); }
}
