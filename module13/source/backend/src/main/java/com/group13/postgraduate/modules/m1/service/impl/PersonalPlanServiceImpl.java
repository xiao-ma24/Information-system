package com.group13.postgraduate.modules.m1.service.impl;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Supplier;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.repository.*;
import com.group13.postgraduate.modules.m1.service.PersonalPlanService;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class PersonalPlanServiceImpl implements PersonalPlanService {
    private final PersonalPlanRepository store;
    private final StudentDirectory students;
    private final SupervisorIdentityDirectory identities;
    private final SupervisorSelectionRepository selections;
    private final AuthorizationService auth;
    public PersonalPlanServiceImpl(PersonalPlanRepository store,StudentDirectory students,
            SupervisorIdentityDirectory identities,SupervisorSelectionRepository selections,AuthorizationService auth) {
        this.store=store;this.students=students;this.identities=identities;this.selections=selections;this.auth=auth;
    }
    private <T> T business(Supplier<T> work) {
        try {return work.get();}
        catch(DuplicateKeyException e) {throw conflict("同一适用范围及版本的方案已经存在，请刷新后查看");}
        catch(DataAccessException e) {throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"PLAN_STORE_UNAVAILABLE","培养计划服务暂时不可用，请稍后重试");}
    }
    private static ApiException conflict(String message) {return new ApiException(HttpStatus.CONFLICT,"PLAN_CONFLICT",message);}
    private static void invalid(String message) {throw new ApiException(HttpStatus.BAD_REQUEST,"PLAN_INVALID",message);}
    private StudentReference student(String id) {
        auth.requirePermission(Permission.TRAINING_PLAN_READ);
        var s=students.find(id).orElseThrow(ApiException::notFound);
        auth.requireStudentRecordAccess(BusinessModule.M1,s.studentId(),s.unitId(),s.batchId());
        return s;
    }
    private void scope(PersonalTrainingPlan p) {
        student(p.studentId());
        auth.requireStudentRecordAccess(BusinessModule.M1,p.studentId(),p.unitId(),p.batchId());
    }
    private String teacher(String id) {
        var selected=selections.findForStudent(id);
        String teacher=selected.or(()->identities.legacyTeacher(id)).orElseThrow(()->conflict("该学生尚未确认导师，请先在导师信息业务完成确认"));
        if(!identities.teacherEnabled(teacher)) throw conflict("指导教师账号不可用，请先核对指导关系");
        return teacher;
    }
    private void currentTeacher(PersonalTrainingPlan p) {
        if(!teacher(p.studentId()).equals(p.teacherId())) throw conflict("指导关系已变化，请取消未完成计划并重新制定");
    }
    private boolean matches(RegisteredTrainingScheme scheme,SupervisorStudent student,PersonalPlanRequest.Context context) {
        var d=scheme.definition();
        return context!=null && d.unitId().equals(student.unitId()) && d.batchId().equals(student.batchId())
                && d.major().equals(student.major()) && d.degreeLevel().equals(context.degreeLevel()) && d.degreeType().equals(context.degreeType());
    }
    public List<Map<String,Object>> students() {
        return business(()->students.visibleTo(auth.requirePermission(Permission.TRAINING_PLAN_READ)).stream().map(s->{
            var result=new LinkedHashMap<String,Object>();result.put("student",s);
            result.put("profile",identities.student(s.studentId()).orElseThrow(ApiException::notFound));
            result.put("context",store.context(s.studentId()));
            result.put("teacherId",selections.findForStudent(s.studentId()).or(()->identities.legacyTeacher(s.studentId())).orElse(""));
            return (Map<String,Object>)result;
        }).toList());
    }
    public void context(String studentId,PersonalPlanRequest.Context input) {
        auth.requireRole(Role.ADMIN);var actor=auth.requirePermission(Permission.TRAINING_PLAN_WRITE);
        business(()->{student(studentId);return store.withStudentLock(studentId,()->{
            if(store.plans(studentId).stream().anyMatch(p->!List.of("CONFIRMED","SUPERSEDED","CANCELLED").contains(p.status())))
                throw conflict("已有未完成计划，请先完成办理或取消，再变更培养信息");
            store.context(studentId,input,actor.businessId());return null;
        });});
    }
    public List<RegisteredTrainingScheme> schemes(String studentId) {
        var actor=auth.requirePermission(Permission.TRAINING_PLAN_READ);
        return business(()->{
            if(studentId!=null && !studentId.isBlank()) {
                student(studentId);
                var profile=identities.student(studentId).orElseThrow(ApiException::notFound);
                return store.schemes().stream().filter(s->matches(s,profile,store.context(studentId))).toList();
            }
            // 没有学生筛选时也只返回当前角色可见学生范围内的方案。
            var visible=students.visibleTo(actor);
            return store.schemes().stream().filter(s->visible.stream().anyMatch(p->p.unitId().equals(s.definition().unitId())
                    && p.batchId().equals(s.definition().batchId()))).toList();
        });
    }
    public RegisteredTrainingScheme register(SchemeDefinition d) {
        auth.requireRole(Role.ADMIN);var actor=auth.requirePermission(Permission.TRAINING_SCHEME_MANAGE);
        if(!actor.managementScopes().contains(new ManagementScope(BusinessModule.M1,d.unitId(),d.batchId()))) throw ApiException.forbidden();
        if(d.courses().stream().map(SchemeDefinition.Course::code).distinct().count()!=d.courses().size()) invalid("方案课程代码不能重复");
        if(d.milestones().stream().map(SchemeDefinition.Milestone::code).distinct().count()!=d.milestones().size()) invalid("培养环节代码不能重复");
        BigDecimal total=d.courses().stream().map(SchemeDefinition.Course::credits).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal degree=d.courses().stream().filter(SchemeDefinition.Course::degreeCourse).map(SchemeDefinition.Course::credits).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(total.compareTo(d.minimumCredits())<0 || degree.compareTo(d.minimumDegreeCredits())<0) invalid("方案可选课程学分不足以满足所填最低要求");
        return business(()->store.register(d,actor.businessId()));
    }
    public List<Map<String,Object>> list(String studentId) {
        return business(()->{
            var visible=students.visibleTo(auth.requirePermission(Permission.TRAINING_PLAN_READ));
            if(studentId!=null && !studentId.isBlank()) {student(studentId);visible=visible.stream().filter(s->s.studentId().equals(studentId)).toList();}
            return visible.stream().flatMap(s->store.plans(s.studentId()).stream()).filter(p->{
                // 管理范围变更时不能只凭当前学生范围读取旧范围的记录。
                try {scope(p);return true;} catch(ApiException e) {if(e.status()==HttpStatus.FORBIDDEN)return false;throw e;}
            }).map(p->view(p,false)).toList();
        });
    }
    public Map<String,Object> detail(String id) {return business(()->{var p=store.find(id);scope(p);return view(p,true);});}
    private Map<String,Object> view(PersonalTrainingPlan p,boolean history) {
        var s=store.scheme(p.schemeId());var result=new LinkedHashMap<String,Object>();
        result.put("record",p);result.put("studentName",students.find(p.studentId()).orElseThrow(ApiException::notFound).studentName());
        result.put("scheme",s);result.put("issues",issues(p.content(),s.definition(),true));
        result.put("totalCredits",credits(p.content(),s.definition(),false));
        result.put("degreeCredits",credits(p.content(),s.definition(),true));
        if(history)result.put("history",store.history(p.planId()));return result;
    }
    public Map<String,Object> create(PersonalPlanRequest.Create input) {
        auth.requireRole(Role.ADMIN);var actor=auth.requirePermission(Permission.TRAINING_PLAN_WRITE);
        return business(()->{var s=student(input.studentId());return store.withStudentLock(s.studentId(),()->{
            var profile=identities.student(s.studentId()).orElseThrow(ApiException::notFound);
            var scheme=store.scheme(input.schemeId());
            if(!matches(scheme,profile,store.context(s.studentId()))) invalid("方案与学生的单位、年级、专业、层次或学位类型不匹配");
            var versions=store.plans(s.studentId());
            if(versions.stream().anyMatch(p->!List.of("CONFIRMED","SUPERSEDED","CANCELLED").contains(p.status()))) throw conflict("该学生已有未完成的计划，请继续办理原计划");
            var p=store.create(s,teacher(s.studentId()),scheme.schemeId(),versions.stream().mapToInt(PersonalTrainingPlan::versionNo).max().orElse(0)+1);
            var previous=versions.stream().filter(v->v.status().equals("CONFIRMED") && v.schemeId().equals(p.schemeId())).findFirst();
            if(previous.isPresent()) {var c=previous.get().content();store.save(p.planId(),new PersonalPlanRequest(0,c.title(),c.courses(),c.milestones(),input.reason()));}
            store.history(p.planId(),actor,"CREATE",input.reason());return view(store.find(p.planId()),true);
        });});
    }
    public Map<String,Object> save(String id,PersonalPlanRequest input) {
        auth.requireRole(Role.ADMIN);var actor=auth.requirePermission(Permission.TRAINING_PLAN_WRITE);
        return business(()->{var initial=store.find(id);scope(initial);return store.withStudentLock(initial.studentId(),()->{
            var p=store.find(id);scope(p);checkRevision(p,input.revision());
            if(!p.editable()) throw conflict("当前计划不能编辑，已备案计划需要新建版本");
            var problems=issues(input,store.scheme(p.schemeId()).definition(),false);
            if(!problems.isEmpty()) invalid(String.join("；",problems));
            store.save(id,input);store.history(id,actor,"SAVE","更新课程及培养环节安排");return view(store.find(id),true);
        });});
    }
    private static void checkRevision(PersonalTrainingPlan p,int revision) {
        if(p.revision()!=revision) throw conflict("该计划已被其他操作更新，请刷新后重试");
    }
    public Map<String,Object> act(String id,String action,PersonalPlanRequest.Action input) {
        boolean teacherAction=action.equals("approve") || action.equals("teacher-return");
        auth.requireRole(teacherAction?Role.TEACHER:Role.ADMIN);
        var actor=auth.requirePermission(teacherAction?Permission.TRAINING_PLAN_REVIEW:
                action.equals("confirm") || action.equals("admin-return")?Permission.TRAINING_PLAN_CONFIRM:Permission.TRAINING_PLAN_WRITE);
        return business(()->{var initial=store.find(id);scope(initial);return store.withStudentLock(initial.studentId(),()->{
            var p=store.find(id);scope(p);checkRevision(p,input.revision());
            String target;
            switch(action) {
                case "submit" -> {if(!p.editable())throw conflict("仅草稿或退回计划可送导师确认");target="WAIT_TEACHER";}
                case "approve", "teacher-return" -> {
                    if(!p.status().equals("WAIT_TEACHER"))throw conflict("计划当前不在导师确认阶段");
                    if(!actor.businessId().equals(p.teacherId()))throw ApiException.forbidden();
                    target=action.equals("approve")?"WAIT_ADMIN":"RETURNED";
                }
                case "confirm", "admin-return" -> {
                    if(!p.status().equals("WAIT_ADMIN"))throw conflict("请先完成导师确认，再办理备案");
                    target=action.equals("confirm")?"CONFIRMED":"RETURNED";
                }
                case "cancel" -> {if(List.of("CONFIRMED","SUPERSEDED","CANCELLED").contains(p.status()))throw conflict("仅未完成计划可以取消");target="CANCELLED";}
                default -> throw ApiException.notFound();
            }
            if(!action.equals("cancel"))currentTeacher(p);
            if(List.of("submit","approve","confirm").contains(action)) {
                var problems=issues(p.content(),store.scheme(p.schemeId()).definition(),true);
                if(!problems.isEmpty())invalid(String.join("；",problems));
            }
            if(target.equals("CONFIRMED")) {
                for(var old:store.plans(p.studentId()))if(old.status().equals("CONFIRMED")) {
                    store.transition(old.planId(),"SUPERSEDED");store.history(old.planId(),actor,"SUPERSEDED","被第"+p.versionNo()+"版计划替代");
                }
            }
            store.transition(id,target);store.history(id,actor,action.toUpperCase(Locale.ROOT).replace('-','_'),input.opinion().strip());
            return view(store.find(id),true);
        });});
    }
    private static BigDecimal credits(PersonalPlanRequest p,SchemeDefinition d,boolean degree) {
        var codes=p.courses().stream().map(PersonalPlanRequest.CourseSelection::courseCode).toList();
        return d.courses().stream().filter(c->codes.contains(c.code()) && (!degree || c.degreeCourse())).map(SchemeDefinition.Course::credits).reduce(BigDecimal.ZERO,BigDecimal::add);
    }
    private static List<String> issues(PersonalPlanRequest p,SchemeDefinition d,boolean complete) {
        var result=new ArrayList<String>();var selected=new HashSet<String>();var arranged=new HashSet<String>();
        for(var c:p.courses()) {
            if(!selected.add(c.courseCode()))result.add("课程不能重复："+c.courseCode());
            if(d.courses().stream().noneMatch(v->v.code().equals(c.courseCode())))result.add("课程不在适用方案中："+c.courseCode());
            if(c.semester()>d.maxSemester())result.add("拟修学期超出方案范围");
        }
        for(var m:p.milestones()) {
            if(!arranged.add(m.code()))result.add("培养环节不能重复："+m.code());
            if(d.milestones().stream().noneMatch(v->v.code().equals(m.code())))result.add("培养环节不在方案中："+m.code());
            if(m.semester()>d.maxSemester())result.add("环节学期超出方案范围");
        }
        if(complete) {
            for(var c:d.courses())if(c.required()&&!selected.contains(c.code()))result.add("缺少必修课程："+c.name());
            for(var m:d.milestones())if(m.required()&&!arranged.contains(m.code()))result.add("缺少培养环节："+m.name());
            if(credits(p,d,false).compareTo(d.minimumCredits())<0)result.add("课程总学分不足"+d.minimumCredits());
            if(credits(p,d,true).compareTo(d.minimumDegreeCredits())<0)result.add("学位课学分不足"+d.minimumDegreeCredits());
        }
        return result.stream().distinct().toList();
    }
}
