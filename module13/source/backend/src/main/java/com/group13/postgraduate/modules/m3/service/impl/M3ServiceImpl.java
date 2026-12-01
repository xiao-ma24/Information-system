package com.group13.postgraduate.modules.m3.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m3.model.dto.M3Requests.*;
import com.group13.postgraduate.modules.m3.model.entity.M3Models.*;
import com.group13.postgraduate.modules.m3.repository.*;
import com.group13.postgraduate.modules.m3.service.M3Service;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;

/** 操作角色、记录范围及节点分别检查；岗位责任不等同于导师关系。 */
@Service
@Profile("auth-mysql & cloud-mysql")
public class M3ServiceImpl implements M3Service {
    private final M3Repository db;
    private final M3Directory people;
    private final CurrentUserService users;
    private final GuidanceRelationshipService guidance;
    private final ObjectMapper mapper;
    private final AuthorizationService auth;

    public M3ServiceImpl(
            M3Repository db,
            M3Directory people,
            CurrentUserService users,
            GuidanceRelationshipService guidance,
            ObjectMapper mapper,
            AuthorizationService auth) {
        this.db = db;
        this.people = people;
        this.users = users;
        this.guidance = guidance;
        this.mapper = mapper;
        this.auth = auth;
    }

    private CurrentUser actor() {
        return users.current();
    }

    private void role(Role role) {
        auth.requireRole(role);
    }

    private boolean adminScope(String unit, String batch) {
        return actor().role() == Role.ADMIN
                && actor().managementScopes()
                        .contains(new ManagementScope(BusinessModule.M3, unit, batch));
    }

    private void admin(String unit, String batch) {
        if (!adminScope(unit, batch)) throw ApiException.forbidden();
    }

    private Student student(String id) {
        return people.student(id).orElseThrow(ApiException::notFound);
    }

    private boolean own(String student) {
        return actor().role() == Role.STUDENT && actor().businessId().equals(student);
    }

    private boolean studentRead(String id, String unit, String batch) {
        return own(id) || adminScope(unit, batch);
    }

    private boolean caseRead(Application a) {
        return studentRead(a.studentId(), a.unitId(), a.batchId())
                        && (actor().role() == Role.STUDENT || !a.status().equals("DRAFT"))
                || actor().role() == Role.TEACHER
                        && a.category().equals("SCHOLARSHIP")
                        && !a.status().equals("DRAFT")
                        && guidance.isActiveSupervisor(actor().businessId(), a.studentId());
    }

    private void access(Application a) {
        if (!caseRead(a)) throw ApiException.forbidden();
        auth.requireStudentRecordAccess(BusinessModule.M3, a.studentId(), a.unitId(), a.batchId());
    }

    private void editable(Application a) {
        if (!own(a.studentId())) throw ApiException.forbidden();
        require(Set.of("DRAFT", "RETURNED").contains(a.status()), "仅草稿或退回申请可编辑");
    }

    private boolean jobManager(Job j) {
        return actor().role() == Role.TEACHER
                        && j.kind().equals("RESEARCH")
                        && j.ownerId().equals(actor().businessId())
                || actor().role() == Role.ADMIN
                        && !j.kind().equals("RESEARCH")
                        && adminScope(j.unitId(), j.batchId());
    }

    private boolean jobRead(Job j) {
        if (actor().role() == Role.TEACHER) return canApprove(j);
        if (actor().role() == Role.ADMIN) return adminScope(j.unitId(), j.batchId());
        var s = student(actor().businessId());
        return s.unitId().equals(j.unitId()) && s.batchId().equals(j.batchId());
    }

    private boolean appointmentRead(Appointment a) {
        return own(a.studentId())
                || jobManager(db.job(a.jobId(), false))
                || canApprove(db.job(a.jobId(), false))
                || adminScope(a.unitId(), a.batchId());
    }

    private boolean canApprove(Job j) {
        return actor().role() == Role.TEACHER
                && j.ownerId().equals(actor().businessId())
                && assignedTeacher(j) != null;
    }

    private Teacher assignedTeacher(Job j) {
        var teacher = people.teacher(j.ownerId()).orElse(null);
        return teacher != null
                        && people.teacherScopes(teacher.teacherId())
                                .contains(new Scope(j.unitId(), j.batchId()))
                ? teacher
                : null;
    }

    private Teacher requireTeacher(String id, String unit, String batch) {
        invalid(id != null && !id.isBlank(), "请指定岗位负责老师");
        var teacher =
                people.teacher(id.strip())
                        .orElseThrow(
                                () ->
                                        new ApiException(
                                                HttpStatus.BAD_REQUEST,
                                                "M3_INVALID_TEACHER",
                                                "请选择有效的教师账号"));
        invalid(
                people.teacherScopes(teacher.teacherId()).contains(new Scope(unit, batch)),
                "负责老师不在该岗位单位和批次的范围内");
        return teacher;
    }

    private JobView jobView(Job j) {
        return JobView.of(j, assignedTeacher(j));
    }

    private void manage(Job j) {
        if (!jobManager(j)) throw ApiException.forbidden();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new ApiException(HttpStatus.CONFLICT, "M3_STATE_CONFLICT", message);
    }

    private static void invalid(boolean condition, String message) {
        if (!condition) throw new ApiException(HttpStatus.BAD_REQUEST, "M3_INVALID_INPUT", message);
    }

    private <T> T store(Supplier<T> action) {
        try {
            return action.get();
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "M3_DUPLICATE", "该项目、期间或岗位的记录已存在，请刷新查询");
        } catch (DataAccessException e) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE, "M3_STORE_UNAVAILABLE", "奖助业务存储暂时不可用，请稍后重试");
        }
    }

    private <T> T write(Supplier<T> action) {
        return store(() -> db.transaction(action));
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private String review(Application a, String action, String opinion, String evidence) {
        return db.review(
                a.id(),
                actor().businessId(),
                actor().role().name(),
                action,
                opinion,
                evidence,
                json(Map.of("record", a, "materials", db.materials(a.id()))));
    }

    private Review lastReview(String id) {
        var r = db.reviews(id);
        require(!r.isEmpty(), "缺少审核依据");
        return r.getLast();
    }

    private CaseView view(Application a) {
        return new CaseView(
                a,
                student(a.studentId()).studentName(),
                db.materials(a.id()),
                db.reviews(a.id()),
                db.publicities(a.id()),
                db.handovers(a.id()));
    }

    private AppointmentView appointmentView(Appointment a) {
        return new AppointmentView(
                a,
                jobView(db.job(a.jobId(), false)),
                student(a.studentId()).studentName(),
                a.status().equals("APPLIED") && canApprove(db.job(a.jobId(), false)),
                db.assessments(a.id()),
                db.allowances(a.id()));
    }

    private static void dates(LocalDate start, LocalDate end) {
        invalid(!end.isBefore(start) && !end.isAfter(start.plusYears(5)), "截止日期须不早于开始日期，期间最多五年");
    }

    public Map<String, Object> context() {
        return store(
                () -> {
                    var u = actor();
                    var students =
                            people.students().stream()
                                    .filter(
                                            s ->
                                                    switch (u.role()) {
                                                        case STUDENT ->
                                                                s.studentId()
                                                                        .equals(u.businessId());
                                                        case TEACHER ->
                                                                guidance.isActiveSupervisor(
                                                                        u.businessId(),
                                                                        s.studentId());
                                                        case ADMIN ->
                                                                adminScope(s.unitId(), s.batchId());
                                                    })
                                    .toList();
                    var scopes =
                            u.role() == Role.TEACHER
                                    ? people.teacherScopes(u.businessId())
                                    : u.role() == Role.ADMIN
                                            ? u.managementScopes().stream()
                                                    .filter(s -> s.module() == BusinessModule.M3)
                                                    .map(s -> new Scope(s.unitId(), s.batchId()))
                                                    .toList()
                                            : students.stream()
                                                    .map(s -> new Scope(s.unitId(), s.batchId()))
                                                    .toList();
                    var teachers =
                            u.role() == Role.ADMIN
                                    ? people.teachers().stream()
                                            .filter(
                                                    t ->
                                                            people
                                                                    .teacherScopes(t.teacherId())
                                                                    .stream()
                                                                    .anyMatch(
                                                                            s ->
                                                                                    adminScope(
                                                                                            s
                                                                                                    .unitId(),
                                                                                            s
                                                                                                    .batchId())))
                                            .toList()
                                    : List.<Teacher>of();
                    return Map.of(
                            "students",
                            students,
                            "scopes",
                            scopes,
                            "role",
                            u.role(),
                            "teachers",
                            teachers);
                });
    }

    public List<Application> applications(String category) {
        return store(
                () -> {
                    invalid(Set.of("SCHOLARSHIP", "HONOR").contains(category), "未知申请类别");
                    if (actor().role() == Role.TEACHER && !category.equals("SCHOLARSHIP"))
                        throw ApiException.forbidden();
                    return db.applications().stream()
                            .filter(a -> a.category().equals(category) && caseRead(a))
                            .toList();
                });
    }

    public CaseView application(String id) {
        return store(
                () -> {
                    var a = db.application(id, false);
                    access(a);
                    return view(a);
                });
    }

    private void category(ApplicationInput i) {
        invalid(
                i.category().equals("SCHOLARSHIP") == i.project().equals("NATIONAL"),
                "国奖与具体荣誉项目不匹配");
    }

    public CaseView createApplication(ApplicationInput i) {
        role(Role.STUDENT);
        category(i);
        return write(
                () ->
                        view(
                                db.application(
                                        db.createApplication(student(actor().businessId()), i),
                                        false)));
    }

    public CaseView updateApplication(String id, ApplicationInput i) {
        category(i);
        return write(
                () -> {
                    var a = db.application(id, true);
                    editable(a);
                    invalid(
                            a.category().equals(i.category())
                                    && a.project().equals(i.project())
                                    && a.period().equals(i.period().strip()),
                            "已保存事项的类别、项目和批次不可更换，请另建申请");
                    db.updateApplication(id, i);
                    return view(db.application(id, false));
                });
    }

    public void deleteApplication(String id) {
        write(
                () -> {
                    var a = db.application(id, true);
                    editable(a);
                    require(a.status().equals("DRAFT"), "正式提交过的申请保留历史，不可删除");
                    db.deleteDraft(id);
                    return null;
                });
    }

    public CaseView submit(String id) {
        return write(
                () -> {
                    var a = db.application(id, true);
                    editable(a);
                    require(!db.materials(id).isEmpty(), "请至少上传一份申请材料");
                    review(a, "SUBMIT", "申请人提交", a.ruleRef());
                    db.transition(
                            id,
                            a.category().equals("SCHOLARSHIP") ? "WAIT_TEACHER" : "WAIT_UNIT",
                            null);
                    return view(db.application(id, false));
                });
    }

    public CaseView decide(String id, Decision i) {
        return write(
                () -> {
                    var a = db.application(id, true);
                    access(a);
                    String stage = a.status();
                    if (stage.equals("WAIT_TEACHER")) role(Role.TEACHER);
                    else {
                        admin(a.unitId(), a.batchId());
                        require(Set.of("WAIT_UNIT", "WAIT_SCHOOL").contains(stage), "当前不是审核节点");
                    }
                    String next =
                            i.action().equals("RETURN")
                                    ? "RETURNED"
                                    : i.action().equals("REJECT")
                                            ? "REJECTED"
                                            : switch (stage) {
                                                case "WAIT_TEACHER" -> "WAIT_UNIT";
                                                case "WAIT_UNIT" -> "UNIT_PUBLICITY";
                                                case "WAIT_SCHOOL" ->
                                                        a.category().equals("SCHOLARSHIP")
                                                                ? "SCHOOL_PUBLICITY"
                                                                : "WAIT_CONFIRM";
                                                default -> throw ApiException.forbidden();
                                            };
                    review(a, stage + "_" + i.action(), i.opinion(), i.evidenceRef());
                    db.transition(id, next, null);
                    return view(db.application(id, false));
                });
    }

    public Material upload(String id, MultipartFile file) {
        application(id);
        role(Role.STUDENT);
        invalid(!file.isEmpty() && file.getSize() <= 5242880, "每份材料须为1字节至5MB");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "M3_FILE_ERROR", "材料读取失败");
        }
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_");
        invalid(!name.isBlank() && name.length() <= 180, "文件名须为1至180字符");
        String lower = name.toLowerCase(Locale.ROOT), type;
        if (lower.endsWith(".pdf") && starts(bytes, new byte[] {37, 80, 68, 70, 45}))
            type = "application/pdf";
        else if (lower.endsWith(".png")
                && starts(bytes, new byte[] {(byte) 137, 80, 78, 71, 13, 10, 26, 10}))
            type = "image/png";
        else if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg"))
                && starts(bytes, new byte[] {(byte) 255, (byte) 216, (byte) 255}))
            type = "image/jpeg";
        else
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "M3_INVALID_FILE", "仅接受内容与扩展名一致的PDF/JPG/PNG");
        var material = new Material(UUID.randomUUID().toString(), id, name, type, bytes.length);
        return write(
                () -> {
                    editable(db.application(id, true));
                    require(db.materials(id).size() < 5, "每项申请最多5份材料");
                    db.material(material, bytes);
                    return material;
                });
    }

    private static boolean starts(byte[] b, byte[] prefix) {
        return b.length >= prefix.length && Arrays.equals(Arrays.copyOf(b, prefix.length), prefix);
    }

    public void removeMaterial(String id, String material) {
        write(
                () -> {
                    editable(db.application(id, true));
                    db.removeMaterial(id, material);
                    return null;
                });
    }

    public Download download(String id, String material) {
        return store(
                () -> {
                    var a = db.application(id, false);
                    access(a);
                    boolean current =
                            db.materials(id).stream().anyMatch(x -> x.id().equals(material));
                    boolean submitted =
                            db.reviews(id).stream()
                                    .anyMatch(
                                            r -> {
                                                try {
                                                    for (var m :
                                                            mapper.readTree(r.snapshotJson())
                                                                    .path("materials"))
                                                        if (m.path("id").asText().equals(material))
                                                            return true;
                                                    return false;
                                                } catch (JsonProcessingException e) {
                                                    throw new IllegalStateException("历史材料快照损坏", e);
                                                }
                                            });
                    if (!current && !submitted) throw ApiException.notFound();
                    var m =
                            db.materialHistory(id).stream()
                                    .filter(x -> x.id().equals(material))
                                    .findFirst()
                                    .orElseThrow(ApiException::notFound);
                    return new Download(m, db.file(id, material));
                });
    }

    public static long workdays(PublicityInput i) {
        var holidays = new HashSet<>(i.holidays());
        var makeup = new HashSet<>(i.makeupDays());
        invalid(Collections.disjoint(holidays, makeup), "同一天不能同时列为休假与补班");
        return i.startsOn()
                .datesUntil(i.endsOn().plusDays(1))
                .filter(
                        d ->
                                makeup.contains(d)
                                        || d.getDayOfWeek().getValue() <= 5
                                                && !holidays.contains(d))
                .count();
    }

    public Publicity publicity(PublicityInput i) {
        role(Role.ADMIN);
        dates(i.startsOn(), i.endsOn());
        return write(
                () -> {
                    invalid(
                            new HashSet<>(i.applicationIds()).size() == i.applicationIds().size(),
                            "公示成员不可重复");
                    var apps =
                            i.applicationIds().stream()
                                    .sorted()
                                    .map(id -> db.application(id, true))
                                    .toList();
                    var first = apps.getFirst();
                    String stage = first.status();
                    require(
                            Set.of("UNIT_PUBLICITY", "SCHOOL_PUBLICITY").contains(stage),
                            "当前不在公示节点");
                    for (var a : apps) {
                        admin(a.unitId(), a.batchId());
                        require(
                                a.status().equals(stage)
                                        && a.period().equals(first.period())
                                        && a.project().equals(first.project()),
                                "公示成员必须为相同项目、批次及节点");
                        require(
                                db.publicities(a.id()).stream().noneMatch(p -> !p.closed()),
                                "已有未结束的公示");
                    }
                    if (stage.equals("UNIT_PUBLICITY"))
                        require(
                                apps.stream().allMatch(a -> a.unitId().equals(first.unitId())),
                                "单位公示不能混合不同单位");
                    int minimum = first.category().equals("SCHOLARSHIP") ? 5 : 1;
                    invalid(i.requiredDays() >= minimum, "国奖每级公示至少5个工作日；个人评优按具体通知填写");
                    invalid(workdays(i) >= i.requiredDays(), "公示日期不足要求的工作日数");
                    String id =
                            db.createPublicity(
                                    i,
                                    stage.equals("UNIT_PUBLICITY") ? "UNIT" : "SCHOOL",
                                    first.period(),
                                    actor().businessId(),
                                    json(
                                            Map.of(
                                                    "holidays",
                                                    i.holidays(),
                                                    "makeupDays",
                                                    i.makeupDays())));
                    for (var a : apps) db.publicityMember(id, a.id(), lastReview(a.id()).id());
                    return db.publicity(id, false);
                });
    }

    public Publicity closePublicity(String id, PublicityClosure i) {
        role(Role.ADMIN);
        return write(
                () -> {
                    var p = db.publicity(id, true);
                    require(!p.closed(), "公示已结束");
                    require(
                            LocalDate.now(ZoneId.of("Asia/Shanghai")).isAfter(p.endsOn()),
                            "公示截止日尚未完整结束");
                    require(Boolean.TRUE.equals(i.objectionsResolved()), "存在未结异议，暂不可结束公示");
                    for (String member : db.publicityMembers(id)) {
                        var a = db.application(member, true);
                        admin(a.unitId(), a.batchId());
                        require(
                                a.status()
                                        .equals(
                                                p.stage().equals("UNIT")
                                                        ? "UNIT_PUBLICITY"
                                                        : "SCHOOL_PUBLICITY"),
                                "成员办理节点已变化");
                        review(
                                a,
                                "CLOSE_" + p.stage() + "_PUBLICITY",
                                "公示期满且异议已处理",
                                i.evidenceRef());
                        db.transition(
                                member,
                                p.stage().equals("UNIT") ? "WAIT_SCHOOL" : "WAIT_CONFIRM",
                                null);
                    }
                    db.closePublicity(id, i.evidenceRef().strip());
                    return db.publicity(id, false);
                });
    }

    public CaseView confirm(String id, Confirmation i) {
        return write(
                () -> {
                    var a = db.application(id, true);
                    admin(a.unitId(), a.batchId());
                    require(a.status().equals("WAIT_CONFIRM"), "须完成评议、审定及适用公示后确认");
                    review(a, "CONFIRM", i.opinion(), i.resultRef());
                    db.transition(id, "CONFIRMED", i.resultRef().strip());
                    return view(db.application(id, false));
                });
    }

    public List<Grant> grants() {
        if (actor().role() == Role.TEACHER) throw ApiException.forbidden();
        return store(() -> db.grants().stream().filter(g -> grantRead(g)).toList());
    }

    private boolean grantRead(Grant g) {
        return adminScope(g.unitId(), g.batchId())
                || own(g.studentId()) && !g.status().equals("DRAFT");
    }

    private void grantInput(GrantInput i) {
        dates(i.startsOn(), i.endsOn());
        invalid(
                !i.eligibility().equals("ELIGIBLE") || i.amount() != null,
                "资格符合时须填写有依据的金额，未知金额不能填0");
    }

    public Grant grant(String id, GrantInput i) {
        role(Role.ADMIN);
        grantInput(i);
        return write(
                () -> {
                    var s = student(i.studentId());
                    admin(s.unitId(), s.batchId());
                    String gid;
                    if (id == null) gid = db.createGrant(s, i);
                    else {
                        var old = db.grant(id, true);
                        admin(old.unitId(), old.batchId());
                        invalid(
                                old.studentId().equals(i.studentId())
                                        && old.period().equals(i.period().strip()),
                                "变更只能修改原学生的原期间核定");
                        require(old.revision() == i.expectedRevision(), "记录已变化，请刷新后修改");
                        db.grantChange(id, old.revision(), json(old), actor().businessId());
                        db.updateGrant(id, i);
                        gid = id;
                    }
                    return db.grant(gid, false);
                });
    }

    public Grant confirmGrant(String id) {
        return write(
                () -> {
                    var g = db.grant(id, true);
                    admin(g.unitId(), g.batchId());
                    require(g.status().equals("DRAFT"), "仅待核定记录可确认");
                    require(!g.eligibility().equals("PENDING"), "资格待核不可确认");
                    db.grantStatus(id, "CONFIRMED");
                    return db.grant(id, false);
                });
    }

    public Map<String, Object> grantDetail(String id) {
        return store(
                () -> {
                    var g = db.grant(id, false);
                    if (!grantRead(g)) throw ApiException.forbidden();
                    return Map.of(
                            "record",
                            g,
                            "changes",
                            db.grantHistory(id),
                            "handovers",
                            db.handovers(id),
                            "payments",
                            g.status().equals("DRAFT") || !g.eligibility().equals("ELIGIBLE")
                                    ? List.of()
                                    : payments("GRANT", id));
                });
    }

    public List<JobView> jobs() {
        return store(
                () ->
                        db.jobs().stream()
                                .filter(
                                        j ->
                                                jobRead(j)
                                                        && (actor().role() != Role.STUDENT
                                                                || j.open()
                                                                        && !j.endsOn()
                                                                                .isBefore(
                                                                                        LocalDate
                                                                                                .now(
                                                                                                        ZoneId
                                                                                                                .of(
                                                                                                                        "Asia/Shanghai")))))
                                .map(this::jobView)
                                .toList());
    }

    public JobView job(JobInput i) {
        dates(i.startsOn(), i.endsOn());
        return write(
                () -> {
                    String responsible;
                    if (actor().role() == Role.TEACHER) {
                        invalid(i.kind().equals("RESEARCH"), "老师仅维护本人助研岗位");
                        if (!people.teacherScopes(actor().businessId())
                                .contains(new Scope(i.unitId().strip(), i.batchId().strip())))
                            throw ApiException.forbidden();
                        invalid(
                                i.responsibleTeacherId() == null
                                        || i.responsibleTeacherId().isBlank()
                                        || i.responsibleTeacherId().equals(actor().businessId()),
                                "助研岗位的负责老师必须为本人");
                        responsible = actor().businessId();
                    } else {
                        admin(i.unitId().strip(), i.batchId().strip());
                        invalid(!i.kind().equals("RESEARCH"), "助研岗位由设岗导师维护");
                        responsible =
                                requireTeacher(
                                                i.responsibleTeacherId(),
                                                i.unitId().strip(),
                                                i.batchId().strip())
                                        .teacherId();
                    }
                    return jobView(db.job(db.createJob(i, responsible), false));
                });
    }

    public JobView jobState(String id, JobState i) {
        return write(
                () -> {
                    var j = db.job(id, true);
                    manage(j);
                    db.jobState(id, i.open());
                    return jobView(db.job(id, false));
                });
    }

    public JobView jobTeacher(String id, JobTeacher i) {
        role(Role.ADMIN);
        return write(
                () -> {
                    var job = db.job(id, true);
                    admin(job.unitId(), job.batchId());
                    invalid(!job.kind().equals("RESEARCH"), "助研岗位负责人为设岗老师，不由管理端更换");
                    require(
                            db.jobAppointments(id).stream()
                                    .noneMatch(
                                            a ->
                                                    a.jobId().equals(id)
                                                            && !Set.of("APPLIED", "WITHDRAWN")
                                                                    .contains(a.status())),
                            "已有选聘结论，不能更换负责老师");
                    var teacher =
                            requireTeacher(i.responsibleTeacherId(), job.unitId(), job.batchId());
                    db.jobTeacher(id, teacher.teacherId());
                    return jobView(db.job(id, false));
                });
    }

    public List<AppointmentView> appointments() {
        return store(
                () ->
                        db.appointments().stream()
                                .filter(this::appointmentRead)
                                .map(this::appointmentView)
                                .toList());
    }

    public AppointmentView apply(String jobId, JobApplication i) {
        role(Role.STUDENT);
        return write(
                () -> {
                    var j = db.job(jobId, true);
                    if (!jobRead(j)) throw ApiException.forbidden();
                    require(assignedTeacher(j) != null, "该岗位尚未指定有效的负责老师，暂不能申请");
                    require(
                            j.open()
                                    && !j.endsOn()
                                            .isBefore(LocalDate.now(ZoneId.of("Asia/Shanghai"))),
                            "岗位未开放或聘任期已结束");
                    require(
                            db.jobAppointments(jobId).stream()
                                    .noneMatch(
                                            a ->
                                                    a.jobId().equals(jobId)
                                                            && own(a.studentId())
                                                            && !Set.of("REJECTED", "WITHDRAWN")
                                                                    .contains(a.status())),
                            "该岗位已有本人待审批申请或有效聘任，请勿重复提交");
                    return appointmentView(
                            db.appointment(
                                    db.apply(j, student(actor().businessId()), i.statement()),
                                    false));
                });
    }

    public AppointmentView withdrawAppointment(String id) {
        role(Role.STUDENT);
        return write(
                () -> {
                    var initial = db.appointment(id, false);
                    if (!own(initial.studentId())) throw ApiException.forbidden();
                    // 与审批、申请保持相同的岗位锁顺序，撤销和审批只能有一个成功。
                    db.job(initial.jobId(), true);
                    var a = db.appointment(id, true);
                    require(a.status().equals("APPLIED"), "仅本人待审批的申请可以撤销，请刷新查看最新状态");
                    db.withdrawAppointment(id);
                    return appointmentView(db.appointment(id, false));
                });
    }

    public AppointmentView hire(String id, Decision i) {
        role(Role.TEACHER);
        return write(
                () -> {
                    // 固定顺序：所有选聘先锁岗位，再锁申请；容量检查与写入在同一事务。
                    var initial = db.appointment(id, false);
                    var job = db.job(initial.jobId(), true);
                    if (!canApprove(job)) throw ApiException.forbidden();
                    var a = db.appointment(id, true);
                    require(a.status().equals("APPLIED"), "申请已办理");
                    invalid(!i.action().equals("RETURN"), "岗位选聘仅接受或拒绝");
                    if (i.action().equals("APPROVE")) {
                        require(
                                !job.endsOn().isBefore(LocalDate.now(ZoneId.of("Asia/Shanghai"))),
                                "岗位聘任期已结束");
                        require(
                                db.jobAppointments(job.id()).stream()
                                                .filter(
                                                        x ->
                                                                x.jobId().equals(job.id())
                                                                        && x.status()
                                                                                .equals("HIRED"))
                                                .count()
                                        < job.capacity(),
                                "岗位聘任名额已满");
                    }
                    db.appointmentDecision(
                            id,
                            i.action().equals("APPROVE") ? "HIRED" : "REJECTED",
                            i,
                            actor().businessId());
                    return appointmentView(db.appointment(id, false));
                });
    }

    public Assessment assess(String id, AssessmentInput i) {
        dates(i.startsOn(), i.endsOn());
        return write(
                () -> {
                    var a = db.appointment(id, true);
                    var j = db.job(a.jobId(), false);
                    manage(j);
                    require(a.status().equals("HIRED"), "仅已聘任记录可考评");
                    invalid(
                            !i.startsOn().isBefore(j.startsOn()) && !i.endsOn().isAfter(j.endsOn()),
                            "考评期间必须在聘任期内");
                    invalid(
                            !i.endsOn().isAfter(LocalDate.now(ZoneId.of("Asia/Shanghai"))),
                            "不能提前登记尚未结束期间的履职结论");
                    require(
                            db.assessments(id).stream()
                                    .noneMatch(
                                            x ->
                                                    !i.endsOn().isBefore(x.startsOn())
                                                            && !i.startsOn().isAfter(x.endsOn())),
                            "同一聘任的考评期间不可重叠");
                    return db.assessment(db.assess(id, i, actor().businessId()));
                });
    }

    public Allowance allowance(String assessment, AllowanceInput i) {
        return write(
                () -> {
                    var s = db.assessment(assessment);
                    var a = db.appointment(s.appointmentId(), true);
                    manage(db.job(a.jobId(), false));
                    require(a.status().equals("HIRED") && s.passed(), "只有有效聘任且考评通过时可核定津贴");
                    return db.allowance(db.allowance(assessment, i, actor().businessId()), false);
                });
    }

    public Map<String, Object> other() {
        if (actor().role() == Role.TEACHER) throw ApiException.forbidden();
        return store(
                () -> {
                    var ps = db.programs().stream().filter(p -> programRead(p)).toList();
                    var ids = ps.stream().map(Program::id).toList();
                    var results =
                            db.otherResults().stream()
                                    .filter(
                                            r ->
                                                    ids.contains(r.programId())
                                                            && (actor().role() == Role.ADMIN
                                                                    || own(r.studentId())))
                                    .toList();
                    return Map.of("programs", ps, "results", results);
                });
    }

    private boolean programRead(Program p) {
        if (actor().role() == Role.ADMIN) return adminScope(p.unitId(), p.batchId());
        if (actor().role() != Role.STUDENT) return false;
        var s = student(actor().businessId());
        return s.unitId().equals(p.unitId()) && s.batchId().equals(p.batchId());
    }

    public Program program(ProgramInput i) {
        admin(i.unitId().strip(), i.batchId().strip());
        return write(() -> db.program(db.program(i)));
    }

    public OtherResult otherResult(String id, OtherResultInput i) {
        return write(
                () -> {
                    var p = db.program(id);
                    admin(p.unitId(), p.batchId());
                    var s = student(i.studentId());
                    admin(s.unitId(), s.batchId());
                    invalid(
                            p.unitId().equals(s.unitId()) && p.batchId().equals(s.batchId()),
                            "学生不在项目适用范围");
                    String rid = db.otherResult(id, i, p.testData());
                    return db.otherResults().stream()
                            .filter(r -> r.id().equals(rid))
                            .findFirst()
                            .orElseThrow();
                });
    }

    private record Resource(String basis, BigDecimal amount, boolean handed, boolean testData) {}

    private String handoverGroup(String type, String id) {
        return switch (type) {
            case "APPLICATION" -> {
                var a = db.application(id, false);
                yield a.project() + "|" + a.period();
            }
            case "GRANT" -> {
                var g = db.grant(id, false);
                yield g.period() + "|" + g.startsOn() + "|" + g.endsOn();
            }
            case "ALLOWANCE" -> {
                var l = db.allowance(id, false);
                var s = db.assessment(l.assessmentId());
                var a = db.appointment(s.appointmentId(), false);
                var j = db.job(a.jobId(), false);
                yield j.kind()
                        + "|"
                        + s.period()
                        + "|"
                        + s.startsOn()
                        + "|"
                        + s.endsOn()
                        + (j.kind().equals("RESEARCH") ? "|" + j.ownerId() : "");
            }
            default -> throw ApiException.notFound();
        };
    }

    private Resource resource(String type, String id, boolean write) {
        return switch (type) {
            case "APPLICATION" -> {
                var a = db.application(id, write);
                if (write) admin(a.unitId(), a.batchId());
                else access(a);
                require(a.status().equals("CONFIRMED"), "申请结果尚未确认");
                yield new Resource(a.resultRef(), null, !db.handovers(id).isEmpty(), a.testData());
            }
            case "GRANT" -> {
                var g = db.grant(id, write);
                if (write) admin(g.unitId(), g.batchId());
                else if (!grantRead(g)) throw ApiException.forbidden();
                require(
                        Set.of("CONFIRMED", "HANDED").contains(g.status())
                                && g.eligibility().equals("ELIGIBLE")
                                && g.amount() != null,
                        "本期资格或金额尚未核定");
                yield new Resource(
                        "REV:" + g.revision(),
                        g.amount(),
                        g.status().equals("HANDED"),
                        g.testData());
            }
            case "ALLOWANCE" -> {
                var l = db.allowance(id, write);
                var s = db.assessment(l.assessmentId());
                var a = db.appointment(s.appointmentId(), false);
                var j = db.job(a.jobId(), false);
                if (write) {
                    if (j.kind().equals("RESEARCH")) manage(j);
                    else admin(a.unitId(), a.batchId());
                } else if (!appointmentRead(a)) throw ApiException.forbidden();
                yield new Resource(
                        l.evidenceRef(), l.amount(), l.status().equals("HANDED"), j.testData());
            }
            default ->
                    throw new ApiException(HttpStatus.BAD_REQUEST, "M3_INVALID_RESOURCE", "未知名单类型");
        };
    }

    public Handover handover(HandoverInput i) {
        return write(
                () -> {
                    invalid(
                            new HashSet<>(i.resourceIds()).size() == i.resourceIds().size(),
                            "名单成员不可重复");
                    var ids = i.resourceIds().stream().sorted().toList();
                    var refs = new LinkedHashMap<String, Resource>();
                    // 每个版本固定成员、采用依据和金额；后续助学金修订另建版本，原版不覆盖。
                    for (String id : ids) {
                        var r = resource(i.resourceType(), id, true);
                        require(!r.handed(), "本版记录已交接，不能重复交接");
                        refs.put(id, r);
                    }
                    var group = handoverGroup(i.resourceType(), ids.getFirst());
                    require(
                            ids.stream()
                                    .allMatch(
                                            id ->
                                                    handoverGroup(i.resourceType(), id)
                                                            .equals(group)),
                            "同版名单必须采用相同项目／岗位渠道和期间，助研不得混合不同设岗导师");
                    String hid = db.handover(i, actor().businessId());
                    for (var entry : refs.entrySet()) {
                        db.handoverMember(
                                hid,
                                entry.getKey(),
                                entry.getValue().basis(),
                                entry.getValue().amount());
                        if (i.resourceType().equals("GRANT"))
                            db.grantStatus(entry.getKey(), "HANDED");
                        if (i.resourceType().equals("ALLOWANCE"))
                            db.allowanceStatus(entry.getKey(), "HANDED");
                    }
                    return db.handovers(ids.getFirst()).stream()
                            .filter(h -> h.id().equals(hid))
                            .findFirst()
                            .orElseThrow();
                });
    }

    public Map<String, Object> handoverDetail(String type, String id) {
        return store(
                () -> {
                    var r = resource(type, id, false);
                    return Map.of(
                            "handovers",
                            db.handovers(id),
                            "payments",
                            payments(type, id),
                            "handed",
                            r.handed());
                });
    }

    public List<Payment> payments(String type, String id) {
        return store(
                () -> {
                    var r = resource(type, id, false);
                    return db.payments(type, id).stream()
                            .filter(p -> p.basisRef().equals(r.basis()))
                            .toList();
                });
    }

    public Payment payment(PaymentInput i) {
        return write(
                () -> {
                    var r = resource(i.resourceType(), i.resourceId(), true);
                    require(r.handed(), "请先登记实际名单交接");
                    var prior =
                            db.payments(i.resourceType(), i.resourceId()).stream()
                                    .filter(p -> p.basisRef().equals(r.basis()))
                                    .toList();
                    var total =
                            prior.stream()
                                    .map(Payment::amount)
                                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                                    .add(i.amount());
                    invalid(
                            r.amount() == null || total.compareTo(r.amount()) <= 0,
                            "本版本回执合计金额不能超过核定金额");
                    String id = db.payment(i, actor().businessId(), r.basis(), r.testData());
                    return db.payments(i.resourceType(), i.resourceId()).stream()
                            .filter(p -> p.id().equals(id))
                            .findFirst()
                            .orElseThrow();
                });
    }
}
