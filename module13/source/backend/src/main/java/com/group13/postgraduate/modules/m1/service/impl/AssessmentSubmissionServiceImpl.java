package com.group13.postgraduate.modules.m1.service.impl;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Supplier;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.repository.*;
import com.group13.postgraduate.modules.m1.service.AssessmentSubmissionService;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** 学生交材料、导师审阅、管理端登记实际考核结论；两阶段分别取号及留痕。 */
@Service
@Profile("auth-mysql & cloud-mysql")
public class AssessmentSubmissionServiceImpl implements AssessmentSubmissionService {
    private final AssessmentSubmissionRepository records;
    private final StudentDirectory directory;
    private final AuthorizationService auth;
    public AssessmentSubmissionServiceImpl(AssessmentSubmissionRepository records, StudentDirectory directory, AuthorizationService auth) {
        this.records=records; this.directory=directory; this.auth=auth;
    }
    private <T> T business(Supplier<T> work) {
        try { return work.get(); }
        catch (DataAccessException error) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"ASSESSMENT_STORE_UNAVAILABLE","考核服务暂时不可用，请稍后重试");
        }
    }
    private void scope(AssessmentSubmission record) {
        var user=auth.requirePermission(Permission.ASSESSMENT_READ);
        var student=directory.find(record.studentId()).orElseThrow(ApiException::forbidden);
        auth.requireStudentRecordAccess(BusinessModule.M1,student.studentId(),student.unitId(),student.batchId());
        auth.requireStudentRecordAccess(BusinessModule.M1,record.studentId(),record.unitId(),record.batchId());
        if (user.role()!=Role.STUDENT && record.status().equals("DRAFT")) throw ApiException.forbidden();
    }
    private void editable(AssessmentSubmission record) {
        auth.requirePermission(Permission.ASSESSMENT_WRITE); auth.requireRole(Role.STUDENT); scope(record);
        if (!record.editable()) conflict("当前申报正在审核或已结束，不能修改");
    }
    private AssessmentSubmission validateInput(AssessmentStage stage, AssessmentSubmissionRequest input, String studentId) {
        input.validateFor(stage);
        if (stage==AssessmentStage.PROPOSAL) return null;
        var proposal=records.find(AssessmentStage.PROPOSAL,input.proposalId()).orElseThrow(() ->
                new ApiException(HttpStatus.BAD_REQUEST,"INVALID_PROPOSAL","请选择本人已通过的开题记录"));
        if (!proposal.studentId().equals(studentId)) throw ApiException.forbidden();
        scope(proposal);
        if (!proposal.status().equals("PASSED")) conflict("中期考核须关联已通过的开题记录");
        if (input.reportDate().isBefore(proposal.assessedOn()))
            invalid("中期报告日期不能早于关联开题的考核日期");
        return proposal;
    }
    private AssessmentSubmissionResponse response(AssessmentSubmission record) {
        AssessmentSubmission proposal=null;
        if (record.stage()==AssessmentStage.MIDTERM) {
            proposal=records.find(AssessmentStage.PROPOSAL,record.content().proposalId()).orElseThrow(ApiException::notFound);
            scope(proposal);
        }
        return new AssessmentSubmissionResponse(record,directory.find(record.studentId()).orElseThrow(ApiException::forbidden).studentName(),
                records.materials(record.submissionId()),records.reviews(record.submissionId()),proposal);
    }
    public List<StudentReference> students() {
        var user=auth.requirePermission(Permission.ASSESSMENT_READ);
        return business(() -> directory.visibleTo(user));
    }
    public List<AssessmentReviewCriterion> criteria(AssessmentStage stage) {
        var user=auth.requirePermission(Permission.ASSESSMENT_READ);
        if (user.role()==Role.STUDENT) throw ApiException.forbidden();
        auth.requirePermission(user.role()==Role.ADMIN ? Permission.ASSESSMENT_CONFIRM : Permission.ASSESSMENT_REVIEW);
        return AssessmentReviewCriterion.forStage(stage,user.role()==Role.ADMIN);
    }
    public List<AssessmentSubmissionResponse> list(AssessmentStage stage, String studentId) {
        var user=auth.requirePermission(Permission.ASSESSMENT_READ);
        return business(() -> {
            var students=directory.visibleTo(user);
            if (studentId!=null && !studentId.isBlank()) {
                var student=directory.find(studentId).orElseThrow(ApiException::forbidden);
                auth.requireStudentRecordAccess(BusinessModule.M1,student.studentId(),student.unitId(),student.batchId());
                students=students.stream().filter(s -> s.studentId().equals(studentId)).toList();
            }
            return records.list(stage,students.stream().map(StudentReference::studentId).toList()).stream()
                    .filter(r -> user.role()==Role.STUDENT || !r.status().equals("DRAFT"))
                    .filter(r -> user.role()!=Role.ADMIN || user.managementScopes().contains(new ManagementScope(BusinessModule.M1,r.unitId(),r.batchId())))
                    .map(this::response).toList();
        });
    }
    public AssessmentSubmissionResponse find(AssessmentStage stage, String id) {
        auth.requirePermission(Permission.ASSESSMENT_READ);
        return business(() -> { var record=records.find(stage,id).orElseThrow(ApiException::notFound); scope(record); return response(record); });
    }
    public AssessmentSubmissionResponse create(AssessmentStage stage, AssessmentSubmissionRequest input) {
        var user=auth.requirePermission(Permission.ASSESSMENT_WRITE); auth.requireRole(Role.STUDENT);
        return business(() -> {
            var student=directory.find(user.businessId()).orElseThrow(ApiException::forbidden);
            validateInput(stage,input,student.studentId());
            return response(records.create(stage,student,input));
        });
    }
    public AssessmentSubmissionResponse update(AssessmentStage stage, String id, AssessmentSubmissionRequest input) {
        return business(() -> records.locked(stage,id,record -> {
            editable(record); validateInput(stage,input,record.studentId()); records.update(id,input);
            return response(records.find(stage,id).orElseThrow());
        }));
    }
    public void delete(AssessmentStage stage, String id) {
        business(() -> records.locked(stage,id,record -> {
            editable(record);
            if (!record.status().equals("DRAFT")) conflict("已提交过的申报保留办理记录，不能删除");
            records.delete(id); return null;
        }));
    }
    public AssessmentSubmissionResponse submit(AssessmentStage stage, String id) {
        return business(() -> records.locked(stage,id,record -> {
            editable(record); validateInput(stage,record.content(),record.studentId());
            var kinds=records.materials(id).stream().map(AssessmentMaterial::kind).toList();
            if (!kinds.containsAll(stage.requiredKinds())) conflict(stage==AssessmentStage.PROPOSAL ? "请分别上传开题报告和文献总结" : "请上传中期报告");
            records.transition(id,"WAIT_TEACHER",null);
            var actor=auth.requirePermission(Permission.ASSESSMENT_WRITE);
            records.review(id,actor.businessId(),actor.role().name(),"SUBMIT","提交申报",null);
            return response(records.find(stage,id).orElseThrow());
        }));
    }
    public AssessmentSubmissionResponse review(AssessmentStage stage, String id, AssessmentDecisionRequest input, boolean admin) {
        var actor=auth.requirePermission(admin ? Permission.ASSESSMENT_CONFIRM : Permission.ASSESSMENT_REVIEW);
        auth.requireRole(admin ? Role.ADMIN : Role.TEACHER);
        if (!(admin ? Set.of("RETURN","PASSED","FAILED") : Set.of("RETURN","APPROVE")).contains(input.decision())) invalid("请选择当前办理环节允许的操作");
        return business(() -> records.locked(stage,id,record -> {
            scope(record);
            if (!record.status().equals(admin ? "WAIT_ADMIN" : "WAIT_TEACHER")) conflict("申报状态已变化，请刷新后办理");
            boolean finalDecision=admin && !input.decision().equals("RETURN");
            var details=validateReview(stage,input,admin,finalDecision);
            if (finalDecision && (input.assessedOn()==null || input.assessedOn().isAfter(LocalDate.now(ZoneId.of("Asia/Shanghai")))
                    || input.assessedOn().isBefore(record.content().reportDate()))) invalid("请填写报告日期至今天之间的实际考核日期");
            String next=input.decision().equals("RETURN") ? (admin ? "ADMIN_RETURNED" : "TEACHER_RETURNED") : admin ? input.decision() : "WAIT_ADMIN";
            records.transition(id,next,finalDecision ? input.assessedOn() : null);
            records.review(id,actor.businessId(),actor.role().name(),next,input.opinion(),details);
            return response(records.find(stage,id).orElseThrow());
        }));
    }
    private AssessmentReviewDetails validateReview(AssessmentStage stage, AssessmentDecisionRequest input, boolean admin, boolean finalDecision) {
        var criteria=AssessmentReviewCriterion.forStage(stage,admin);
        var checks=new HashMap<String,AssessmentDecisionRequest.Check>();
        if (input.checks()==null) invalid("请逐项填写内容审查意见");
        for (var check:input.checks()) {
            if (checks.put(check.code(),check)!=null) invalid("审查项目不能重复");
        }
        if (!checks.keySet().equals(new HashSet<>(criteria.stream().map(AssessmentReviewCriterion::code).toList())))
            invalid("请按当前阶段和角色完整填写审查项目");
        var saved=new ArrayList<AssessmentReviewDetails.Check>();
        for (var criterion:criteria) {
            var check=checks.get(criterion.code());
            if (check.result().equals("NOT_APPLICABLE") && !criterion.allowNotApplicable()) invalid("该审查项目不能选择不涉及");
            if (Set.of("APPROVE","PASSED").contains(input.decision()) && check.result().equals("NEEDS_WORK"))
                invalid("仍有待完善项目，请退回补充或登记未通过");
            saved.add(new AssessmentReviewDetails.Check(criterion.code(),criterion.label(),check.result(),check.comment().strip()));
        }
        String members=input.committeeMembers()==null ? "" : input.committeeMembers().strip();
        if (!admin && !members.isEmpty()) invalid("考核小组由管理端登记");
        if (finalDecision && members.isEmpty()) invalid("请填写实际考核小组成员");
        return new AssessmentReviewDetails(members,List.copyOf(saved));
    }
    public AssessmentMaterial upload(AssessmentStage stage, String id, String kind, MultipartFile file) {
        find(stage,id); auth.requireRole(Role.STUDENT); auth.requirePermission(Permission.ASSESSMENT_WRITE);
        if (!stage.accepts(kind)) invalid("请选择当前阶段允许的材料类型");
        if (file.isEmpty() || file.getSize()>5*1024*1024) invalid("每份材料须为1字节至5MB");
        byte[] bytes;
        try { bytes=file.getBytes(); }
        catch (IOException error) { throw new ApiException(HttpStatus.BAD_REQUEST,"FILE_READ_ERROR","材料读取失败，请重新选择文件"); }
        String name=Optional.ofNullable(file.getOriginalFilename()).orElse("材料").replace('\\','/');
        name=name.substring(name.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]","_");
        if (name.isBlank() || name.length()>180) invalid("文件名不能为空且不能超过180个字符");
        String lower=name.toLowerCase(Locale.ROOT), type;
        if (lower.endsWith(".pdf") && starts(bytes,new byte[]{37,80,68,70,45})) type="application/pdf";
        else if (lower.endsWith(".png") && starts(bytes,new byte[]{(byte)137,80,78,71,13,10,26,10})) type="image/png";
        else if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg")) && starts(bytes,new byte[]{(byte)255,(byte)216,(byte)255})) type="image/jpeg";
        else { invalid("请上传PDF、JPG或PNG材料，文件内容须与扩展名一致"); return null; }
        var material=new AssessmentMaterial(UUID.randomUUID().toString(),id,kind,name,type,bytes.length);
        return business(() -> records.locked(stage,id,record -> {
            editable(record);
            if (records.materials(id).size()>=5) conflict("每份申报最多上传5份材料");
            records.addMaterial(material,bytes); return material;
        }));
    }
    public void removeMaterial(AssessmentStage stage, String id, String materialId) {
        business(() -> records.locked(stage,id,record -> { editable(record); records.removeMaterial(id,materialId); return null; }));
    }
    public Download download(AssessmentStage stage, String id, String materialId) {
        return business(() -> {
            var record=records.find(stage,id).orElseThrow(ApiException::notFound); scope(record);
            var material=records.materials(id).stream().filter(m -> m.materialId().equals(materialId)).findFirst().orElseThrow(ApiException::notFound);
            return new Download(material,records.file(id,materialId));
        });
    }
    private static boolean starts(byte[] bytes, byte[] prefix) { return bytes.length>=prefix.length && Arrays.equals(Arrays.copyOf(bytes,prefix.length),prefix); }
    private static void conflict(String message) { throw new ApiException(HttpStatus.CONFLICT,"STATE_CONFLICT",message); }
    private static void invalid(String message) { throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_ASSESSMENT",message); }
}
