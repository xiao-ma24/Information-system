package com.group13.postgraduate.modules.m1.service;

import java.util.*;
import java.util.function.Supplier;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.model.entity.TrainingProgress.*;
import com.group13.postgraduate.modules.m1.repository.*;
import com.group13.postgraduate.modules.m1.repository.JdbcTrainingProgressRepository.*;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@Profile("auth-mysql & cloud-mysql")
public class TrainingProgressService {
    private final JdbcTrainingProgressRepository db;
    private final PersonalPlanRepository plans;
    private final StudentDirectory students;
    private final SupervisorIdentityDirectory identities;
    private final AuthorizationService auth;
    private final CurrentUserService users;
    public TrainingProgressService(JdbcTrainingProgressRepository db,PersonalPlanRepository plans,StudentDirectory students,
            SupervisorIdentityDirectory identities,AuthorizationService auth,CurrentUserService users) {
        this.db=db;this.plans=plans;this.students=students;this.identities=identities;this.auth=auth;this.users=users;
    }
    private <T> T business(Supplier<T> work) {
        try {return work.get();}
        catch(DataAccessException e) {throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"PROGRESS_STORE_UNAVAILABLE","培养核对资料暂不可用，请稍后重试；缺失资料不能视为已完成");}
    }
    private static void conflict(String text) {throw new ApiException(HttpStatus.CONFLICT,"PROGRESS_CONFLICT",text);}
    private static void invalid(String text) {throw new ApiException(HttpStatus.BAD_REQUEST,"PROGRESS_INVALID",text);}
    private CurrentUser admin() {auth.requireRole(Role.ADMIN);return auth.requirePermission(Permission.PROGRESS_CHECK);}
    private StudentReference student(String id) {
        auth.requirePermission(Permission.PROGRESS_READ);
        var s=students.find(id).orElseThrow(ApiException::notFound);
        auth.requireStudentRecordAccess(BusinessModule.M1,id,s.unitId(),s.batchId());return s;
    }
    private Check check(String id) {
        var c=db.find(id);student(c.studentId());
        auth.requireStudentRecordAccess(BusinessModule.M1,c.studentId(),c.unitId(),c.batchId());return c;
    }
    private void latest(Check c) {if(!db.checks(c.studentId()).getFirst().checkId().equals(c.checkId()))conflict("已有更新的核对版本，请打开最新记录办理");}
    private void revision(int actual,int expected) {if(actual!=expected)conflict("记录已更新，请刷新后重试");}
    private PersonalTrainingPlan effective(String student) {return plans.plans(student).stream().filter(p->p.status().equals("CONFIRMED")).findFirst().orElse(null);}
    public List<StudentReference> students() {return business(()->students.visibleTo(auth.requirePermission(Permission.PROGRESS_READ)));}
    public List<Check> list(String studentId) {
        return business(()->{
            var visible=students();if(studentId!=null&&!studentId.isBlank()){student(studentId);visible=visible.stream().filter(s->s.studentId().equals(studentId)).toList();}
            return visible.stream().flatMap(s->db.checks(s.studentId()).stream()).filter(c->{
                try {check(c.checkId());return true;}catch(ApiException e){if(e.status()==HttpStatus.FORBIDDEN)return false;throw e;}
            }).toList();
        });
    }
    public Map<String,Object> overview(String id) {return business(()->{
        var s=student(id);var p=effective(id);var m=new LinkedHashMap<String,Object>();
        m.put("student",s);m.put("aggregate",aggregate(s));m.put("evidence",db.evidence(id,s.unitId(),s.batchId()));
        m.put("rules",p==null?List.of():db.rules(p.schemeId()));m.put("checks",list(id));return m;
    });}
    public Rule rule(String studentId,ProgressRequest.Rule input) {
        var actor=admin();return business(()->plans.withStudentLock(studentId,()->{
            student(studentId);var p=effective(studentId);
            if(p==null||!p.schemeId().equals(input.schemeId()))invalid("请选择当前有效计划对应的方案");
            var scheme=plans.scheme(input.schemeId()).definition();
            if(!actor.managementScopes().contains(new ManagementScope(BusinessModule.M1,scheme.unitId(),scheme.batchId())))throw ApiException.forbidden();
            if(input.minimumForeignActivities()>input.minimumActivities())invalid("外语活动次数不能大于总次数");
            return db.addRule(input,actor);
        }));
    }
    public void evidence(String studentId,ProgressRequest.Evidence input) {
        var actor=admin();business(()->plans.withStudentLock(studentId,()->{
            var s=student(studentId);var p=effective(studentId);if(p==null)conflict("请先完成培养计划备案");
            if(input.courses().stream().map(ProgressRequest.Course::code).distinct().count()!=input.courses().size())invalid("课程代码不能重复");
            var allowed=plans.scheme(p.schemeId()).definition().courses().stream().map(SchemeDefinition.Course::code).toList();
            if(input.courses().stream().anyMatch(c->!allowed.contains(c.code())))invalid("存在方案外课程，请先核对课程映射或修订计划");
            if(input.coverage().equals("UNAVAILABLE")&&!input.courses().isEmpty())invalid("来源不可用时不能填写成绩结果");
            db.evidence(s,input,actor);return null;
        }));
    }
    private static Item item(String code,String name,String status,String detail,List<String> evidence) {return new Item(code,name,status,detail,evidence);}
    private Snapshot aggregate(StudentReference s) {return aggregate(s,BusinessModule.M1);}
    private Snapshot aggregate(StudentReference s,BusinessModule module) {
        var items=new ArrayList<Item>();var p=effective(s.studentId());
        if(p==null) {
            items.add(item("PLAN","个人培养计划","UNKNOWN","尚无已备案有效计划，无法确定课程和环节要求",List.of()));
            return new Snapshot(s.studentId(),s.studentName(),"","","","","未确定适用要求",false,null,null,items,"");
        }
        auth.requireStudentRecordAccess(module,p.studentId(),p.unitId(),p.batchId());
        var scheme=plans.scheme(p.schemeId());var d=scheme.definition();
        var profile=identities.student(s.studentId()).orElseThrow(ApiException::notFound);var context=plans.context(s.studentId());
        boolean matched=context!=null&&s.unitId().equals(d.unitId())&&s.batchId().equals(d.batchId())&&profile.major().equals(d.major())
                &&context.degreeLevel().equals(d.degreeLevel())&&context.degreeType().equals(d.degreeType());
        items.add(item("PLAN","已备案计划与适用要求",matched?"SATISFIED":"UNKNOWN",matched?"计划已备案，适用信息一致":"当前学籍适配信息与方案不一致，请重新核对计划",List.of(p.planId(),scheme.schemeId())));
        var ev=db.evidence(s.studentId(),s.unitId(),s.batchId());var evidence=ev==null?null:ev.content();boolean complete=evidence!=null&&evidence.coverage().equals("COMPLETE");
        var passed=new HashSet<String>();var failed=new HashSet<String>();
        if(evidence!=null)for(var c:evidence.courses()){if(c.result().equals("PASSED"))passed.add(c.code());if(c.result().equals("FAILED"))failed.add(c.code());}
        BigDecimal total=BigDecimal.ZERO,degree=BigDecimal.ZERO;
        var evidenceIds=ev==null?List.<String>of():List.of(ev.id(),evidence.source(),evidence.asOf().toString());
        items.add(item("COURSE_SOURCE","课程成绩来源覆盖",complete?"SATISFIED":"UNKNOWN",ev==null?"成绩来源尚未提供":evidence.coverage()+"；"+evidence.source()+"；截至"+evidence.asOf(),evidenceIds));
        var selected=p.content().courses().stream().map(PersonalPlanRequest.CourseSelection::courseCode).toList();
        for(var c:d.courses()) {
            if(passed.contains(c.code())){total=total.add(c.credits());if(c.degreeCourse())degree=degree.add(c.credits());}
            if(c.required()||selected.contains(c.code()))items.add(item("COURSE:"+c.code(),c.name(),passed.contains(c.code())?"SATISFIED":failed.contains(c.code())?"FAILED":complete?"MISSING":"UNKNOWN",
                    passed.contains(c.code())?"来源登记已通过；按方案计"+c.credits()+"学分":failed.contains(c.code())?"来源登记未通过":"尚无有效通过记录；计划安排不代表获得学分",evidenceIds));
        }
        items.add(item("TOTAL_CREDITS","已取得总学分",complete?(total.compareTo(d.minimumCredits())>=0?"SATISFIED":"MISSING"):"UNKNOWN",complete?total+" / "+d.minimumCredits():"来源不完整，已取得总学分未知",evidenceIds));
        items.add(item("DEGREE_CREDITS","已取得学位课学分",complete?(degree.compareTo(d.minimumDegreeCredits())>=0?"SATISFIED":"MISSING"):"UNKNOWN",complete?degree+" / "+d.minimumDegreeCredits():"来源不完整，已取得学位课学分未知",evidenceIds));
        var assessments=db.stages("m1_assessment_submission",s.studentId(),s.unitId(),s.batchId());
        var practices=db.stages("m1_practice_submission",s.studentId(),s.unitId(),s.batchId());
        var academics=db.stages("m1_academic_submission",s.studentId(),s.unitId(),s.batchId());
        var rules=db.rules(scheme.schemeId());var rule=rules.isEmpty()?null:rules.getFirst();
        var codes=new LinkedHashSet<String>();for(var m:d.milestones())if(m.required())codes.add(m.code());
        for(var m:p.content().milestones())codes.add(m.code());
        var core=new HashSet<>(List.of("PROPOSAL","MIDTERM","ACADEMIC"));if(d.degreeType().equals("PROFESSIONAL"))core.add("PRACTICE");
        boolean covered=codes.containsAll(core);
        items.add(item("REQUIREMENT_COVERAGE","培养环节要求覆盖",covered?"SATISFIED":"UNKNOWN",covered?"已覆盖开题、中期、学术活动及适用的专业实践":"方案未覆盖基础培养环节，请先核实完整要求并修订方案",List.of(scheme.schemeId())));
        for(String code:codes) {
            String name=d.milestones().stream().filter(m->m.code().equals(code)).map(SchemeDefinition.Milestone::name).findFirst().orElse(code);
            List<Map<String,Object>> source;String status,detail;
            if(code.equals("ACADEMIC")) {
                source=academics.stream().filter(a->a.get("status").equals("CONFIRMED")&&Boolean.TRUE.equals(a.get("recognized")))
                        .filter(a->db.decode(a.get("content").toString(),AcademicSubmissionRequest.class).category().equals("ACTIVITY")).toList();
                long foreign=source.stream().filter(a->{String lang=db.decode(a.get("content").toString(),AcademicSubmissionRequest.class).languageCode();return "EN".equals(lang)||"OTHER".equals(lang);}).count();
                status=rule==null?"UNKNOWN":source.size()>=rule.definition().minimumActivities()&&foreign>=rule.definition().minimumForeignActivities()?"SATISFIED":"MISSING";
                detail=rule==null?"尚未登记本方案学术活动次数要求及依据": "已认定活动"+source.size()+" / "+rule.definition().minimumActivities()+"；外语活动"+foreign+" / "+rule.definition().minimumForeignActivities();
            } else if(Set.of("PROPOSAL","MIDTERM","PRACTICE").contains(code)) {
                source=code.equals("PRACTICE")?practices:assessments.stream().filter(a->a.get("stage").equals(code)).toList();
                boolean pass=source.stream().anyMatch(a->a.get("status").equals("PASSED"));
                boolean fail=source.stream().anyMatch(a->a.get("status").equals("FAILED"));
                status=pass?"SATISFIED":fail?"FAILED":"MISSING";detail=pass?"已有管理端登记通过结论":fail?"存在未通过结论，尚无通过记录":"尚无已通过结论；草稿、提交及导师同意不计通过";
            } else {source=List.of();status="UNKNOWN";detail="本环节尚无结果适配器，请核实来源，不能自动判定完成";}
            items.add(item("STAGE:"+code,name,status,detail,source.stream().map(a->a.get("id").toString()).toList()));
        }
        String stamp=db.json(List.of(p,scheme,context==null?"":context,profile,ev==null?"":ev,rules,assessments,practices,academics));
        return new Snapshot(s.studentId(),s.studentName(),p.planId(),scheme.schemeId(),d.versionLabel(),rule==null?"":rule.id(),Objects.toString(d.source(),"")+(rule==null?"":"；活动要求："+rule.definition().source()),
                d.demonstration()||(evidence!=null&&evidence.demonstration())||(rule!=null&&rule.definition().demonstration()),complete?total:null,complete?degree:null,items,hash(stamp));
    }
    private String hash(Object value) {
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(db.json(value).getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private boolean stale(Check c) {return !c.fingerprint().equals(hash(aggregate(student(c.studentId()))));}
    public Map<String,Object> detail(String id) {return business(()->view(check(id)));}
    private Map<String,Object> view(Check c) {
        var m=new LinkedHashMap<String,Object>();m.put("record",c);m.put("stale",stale(c));
        m.put("latest",db.checks(c.studentId()).getFirst().checkId().equals(c.checkId()));
        m.put("corrections",db.corrections(c.checkId()).stream().map(x->Map.of("record",x,"materials",db.materials(x.correctionId()))).toList());
        m.put("events",db.events(c.checkId()));m.put("handoff",db.handoff(c.checkId()));return m;
    }
    public Map<String,Object> create(String studentId,ProgressRequest.Create input) {
        var actor=admin();return business(()->plans.withStudentLock(studentId,()->{
            var s=student(studentId);var versions=db.checks(studentId);var previous=versions.isEmpty()?null:versions.getFirst();
            revision(previous==null?0:previous.version(),input.expectedVersion());
            var snapshot=aggregate(s);String id=db.create(s,snapshot,hash(snapshot),previous,actor);
            db.event(id,null,actor,previous==null?"COLLECT":"RECHECK",input.reason());return view(db.find(id));
        }));
    }
    public Map<String,Object> review(String id,ProgressRequest.Review input) {
        var actor=admin();return business(()->{var first=check(id);return plans.withStudentLock(first.studentId(),()->{
            var c=check(id);latest(c);revision(c.revision(),input.revision());if(!c.status().equals("DRAFT"))conflict("已发布核对不可修改，请重新核对形成新版本");
            if(stale(c))conflict("来源记录或要求已变化，请重新汇集核对");
            var codes=c.snapshot().items().stream().map(Item::code).collect(java.util.stream.Collectors.toSet());
            var reviewed=input.items().stream().map(ProgressRequest.ItemReview::code).collect(java.util.stream.Collectors.toSet());
            if(input.items().size()!=codes.size()||!codes.equals(reviewed))invalid("请逐项核对全部项目并填写意见，不能遗漏或重复");
            String status=c.snapshot().items().stream().allMatch(i->i.status().equals("SATISFIED"))?"COMPLETE":
                    c.snapshot().items().stream().anyMatch(i->i.status().equals("UNKNOWN"))?"UNKNOWN":"INCOMPLETE";
            db.review(id,status,input);db.event(id,null,actor,"PUBLISH",input.opinion());return view(db.find(id));
        });});
    }
    public Map<String,Object> summary(String id) {return business(()->{
        var c=check(id);var m=new LinkedHashMap<String,Object>();boolean outdated=stale(c)||!db.checks(c.studentId()).getFirst().checkId().equals(id);
        m.put("checkId",id);m.put("version",c.version());m.put("studentId",c.studentId());m.put("planId",c.snapshot().planId());
        m.put("status",outdated?"STALE":c.status());m.put("demonstration",c.snapshot().demonstration());
        m.put("earnedCredits",c.snapshot().earnedCredits());m.put("earnedDegreeCredits",c.snapshot().earnedDegreeCredits());
        m.put("issues",c.snapshot().items().stream().filter(i->!i.status().equals("SATISFIED")).toList());
        m.put("scope","仅针对本次方案及已覆盖培养项目；不构成毕业、答辩或授位资格结论");return m;
    });}
    public Handoff sendToDegree(String id,ProgressRequest.Send input) {
        var actor=admin();return business(()->{var first=check(id);return plans.withStudentLock(first.studentId(),()->{
            var c=check(id);latest(c);revision(c.revision(),input.revision());
            if(c.status().equals("DRAFT"))conflict("请先完成逐项核对并发布结果，再发送培养摘要");
            if(stale(c))conflict("培养记录已变化，请重新核对后发送摘要");
            var previous=db.handoff(id);if(previous!=null)return previous;
            var payload=new DegreeSummary(id,c.version(),c.status(),c.snapshot(),c.review(),
                    "培养完成情况供学位管理审核参考；是否满足进入毕业、答辩及授位流程由学位管理另行审核");
            var receipt=db.send(c,payload,actor);db.event(id,null,actor,"SEND_DEGREE","培养摘要已送达学位管理");return receipt;
        });});
    }
    /** M2管理员按自身管理范围读取已送达快照，不要求兼任M1管理员。 */
    public List<Map<String,Object>> degreeInbox() {
        auth.requireRole(Role.ADMIN);var actor=users.current();return business(()->{
            var result=new ArrayList<Map<String,Object>>();
            for(var scope:actor.managementScopes())if(scope.module()==BusinessModule.M2) {
                for(var receipt:db.handoffs(scope.unitId(),scope.batchId())) {
                    var current=students.find(receipt.studentId()).orElse(null);
                    // 当前学籍和送达时范围均需匹配，避免转院系后泄露历史材料。
                    if(current==null||!current.unitId().equals(receipt.unitId())||!current.batchId().equals(receipt.batchId()))continue;
                    auth.requireStudentRecordAccess(BusinessModule.M2,current.studentId(),current.unitId(),current.batchId());
                    var c=db.find(receipt.checkId());
                    boolean outdated=!db.checks(c.studentId()).getFirst().checkId().equals(c.checkId())
                            ||!c.fingerprint().equals(hash(aggregate(current,BusinessModule.M2)));
                    result.add(Map.of("receipt",receipt,"stale",outdated));
                }
            }
            result.sort(Comparator.comparing((Map<String,Object> x)->((Handoff)x.get("receipt")).sentAt()).reversed());
            return result;
        });
    }
    private void correctionOpen(Check c) {latest(c);if(Set.of("DRAFT","COMPLETE").contains(c.status()))conflict("仅有问题的已发布核对可办理补正");}
    public Map<String,Object> correction(String id,ProgressRequest.Correction input) {
        auth.requireRole(Role.STUDENT);var actor=auth.requirePermission(Permission.PROGRESS_CORRECT);
        return business(()->{var first=check(id);return plans.withStudentLock(first.studentId(),()->{
            var c=check(id);correctionOpen(c);
            if(c.snapshot().items().stream().noneMatch(i->i.code().equals(input.itemCode())&&!i.status().equals("SATISFIED")))invalid("请选择本次核对的缺项或待核实项");
            if(db.corrections(id).stream().anyMatch(x->x.itemCode().equals(input.itemCode())&&Set.of("DRAFT","SUBMITTED").contains(x.status())))conflict("该问题已有待办理补正");
            String cid=db.addCorrection(id,input,actor);db.event(id,cid,actor,"CORRECTION_CREATE",input.explanation());return view(c);
        });});
    }
    public Map<String,Object> correctionAction(String id,String cid,String action,ProgressRequest.Action input) {
        var actor=switch(action){case "submit", "withdraw"->{auth.requireRole(Role.STUDENT);yield auth.requirePermission(Permission.PROGRESS_CORRECT);}case "guide"->{auth.requireRole(Role.TEACHER);yield auth.requirePermission(Permission.PROGRESS_GUIDE);}default->admin();};
        return business(()->{var first=check(id);return plans.withStudentLock(first.studentId(),()->{
            var c=check(id);correctionOpen(c);var x=db.correction(id,cid);revision(x.revision(),input.revision());
            if(action.equals("withdraw")){if(!Set.of("DRAFT","SUBMITTED").contains(x.status()))conflict("已办理补正不能撤回");db.transition(cid,"WITHDRAWN");}
            else if(action.equals("submit")){if(!x.status().equals("DRAFT"))conflict("仅草稿补正可提交");db.transition(cid,"SUBMITTED");}
            else {if(!x.status().equals("SUBMITTED"))conflict("请先由学生提交补正");
                if(action.equals("guide"))db.transition(cid,"SUBMITTED");
                else if(action.equals("accept")||action.equals("return"))db.transition(cid,action.equals("accept")?"ACCEPTED":"RETURNED");
                else throw ApiException.notFound();}
            db.event(id,cid,actor,action.toUpperCase(Locale.ROOT),input.opinion());return view(c);
        });});
    }
    public Material upload(String id,String cid,MultipartFile file) {
        auth.requireRole(Role.STUDENT);var actor=auth.requirePermission(Permission.PROGRESS_CORRECT);check(id);
        if(file.isEmpty()||file.getSize()>5*1024*1024)invalid("每份证明须为1字节至5MB");
        byte[] bytes;try{bytes=file.getBytes();}catch(java.io.IOException e){invalid("材料读取失败");return null;}
        String name=Optional.ofNullable(file.getOriginalFilename()).orElse("").replace('\\','/');name=name.substring(name.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]","_");
        if(name.isBlank()||name.length()>180)invalid("文件名须为1至180个字符");
        String lower=name.toLowerCase(Locale.ROOT),type;
        if(lower.endsWith(".pdf")&&starts(bytes,new byte[]{37,80,68,70,45}))type="application/pdf";
        else if(lower.endsWith(".png")&&starts(bytes,new byte[]{(byte)137,80,78,71,13,10,26,10}))type="image/png";
        else if((lower.endsWith(".jpg")||lower.endsWith(".jpeg"))&&starts(bytes,new byte[]{(byte)255,(byte)216,(byte)255}))type="image/jpeg";
        else {invalid("证明仅支持内容与扩展名一致的PDF、PNG、JPG");return null;}
        var material=new Material(UUID.randomUUID().toString(),cid,name,type,bytes.length);
        return business(()->{var first=check(id);return plans.withStudentLock(first.studentId(),()->{
            var c=check(id);correctionOpen(c);var x=db.correction(id,cid);if(!x.status().equals("DRAFT"))conflict("仅补正草稿可追加证明");
            if(db.materials(cid).size()>=5)invalid("每次补正最多5份证明");db.material(material,bytes);db.event(id,cid,actor,"UPLOAD",material.fileName());return material;
        });});
    }
    private static boolean starts(byte[] bytes,byte[] prefix){return bytes.length>=prefix.length&&Arrays.equals(Arrays.copyOf(bytes,prefix.length),prefix);}
    public record Download(Material metadata,byte[] bytes) {}
    public Download download(String id,String cid,String mid) {return business(()->{check(id);db.correction(id,cid);var m=db.materials(cid).stream().filter(v->v.materialId().equals(mid)).findFirst().orElseThrow(ApiException::notFound);return new Download(m,db.file(cid,mid));});}
}
