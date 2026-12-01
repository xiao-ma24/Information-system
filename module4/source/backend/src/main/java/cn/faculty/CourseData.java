package cn.faculty;

import static cn.faculty.Core.*;
import static cn.faculty.CourseRoster.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
@ConditionalOnProperty(name = "faculty.course-data", havingValue = "true")
class CourseData implements ApplicationRunner {
    private final Core db;
    private final Identity identity;
    private final PasswordEncoder passwords;
    private final Employees employees;
    private final Cases cases;
    private final Attachments attachments;
    private final TrainingPlans plans;
    private final Exchange exchange;
    private final AssessmentScores scores;
    private final Assessments assessments;
    private final Operations operations;
    private final String demoPassword;

    CourseData(Core db, Identity identity, PasswordEncoder passwords, Employees employees, Cases cases,
               Attachments attachments, TrainingPlans plans, Exchange exchange, AssessmentScores scores,
               Assessments assessments, Operations operations, @Value("${faculty.demo-password}") String demoPassword) {
        this.db = db;
        this.identity = identity;
        this.passwords = passwords;
        this.employees = employees;
        this.cases = cases;
        this.attachments = attachments;
        this.plans = plans;
        this.exchange = exchange;
        this.scores = scores;
        this.assessments = assessments;
        this.operations = operations;
        this.demoPassword = demoPassword;
    }

    record Person(Staff staff, String id, Authentication auth) {}
    record Plan(String name, String type, LocalDate start, int hours) {}
    record Trip(String status, LocalDate back) {}

    private static final List<Plan> PLANS = List.of(
        new Plan("课程演示·师德规范与岗位责任", "01", LocalDate.of(2026, 3, 19), 8),
        new Plan("课程演示·高校数据治理与个人信息保护", "02", LocalDate.of(2026, 4, 16), 12),
        new Plan("课程演示·校园应急处置在线研修", "03", LocalDate.of(2026, 5, 12), 6),
        new Plan("课程演示·跨校业务服务跟岗实践", "05", LocalDate.of(2026, 6, 8), 24),
        new Plan("课程演示·教育管理学历继续学习", "06", LocalDate.of(2026, 2, 2), 32),
        new Plan("课程演示·高校国际交流专题研修", "04", LocalDate.of(2026, 7, 6), 40),
        new Plan("课程演示·数字校园学期末工作坊", "02", LocalDate.of(2026, 12, 9), 0));

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = IOException.class)
    public void run(ApplicationArguments arguments) throws IOException {
        db.one("SELECT org_id FROM t_org WHERE org_id=? FOR UPDATE", ROOT);
        if (db.count("SELECT COUNT(*) FROM t_audit WHERE action='IMPORT' AND object_type='COURSE_DATA' AND object_id=?", BATCH) > 0) {
            System.out.println("Course data already loaded: " + BATCH);
            return;
        }
        require(!db.today().isBefore(SAMPLE_DATE), "本批课程样本适用于 2026 年 11 月 24 日及以后。");
        require(demoPassword.length() >= 14 && demoPassword.getBytes(StandardCharsets.UTF_8).length <= 72,
            "请设置本机演示密码后再导入课程样本。");
        String originalHr = string(db.one("SELECT u.user_id FROM t_user u JOIN t_user_scope s ON s.user_id=u.user_id WHERE s.role_code='HR' AND s.scope_mode='ALL' ORDER BY u.user_id LIMIT 1"), "user_id");
        var roster = staff();
        Map<String, Staff> leaders = roster.stream().sorted(Comparator.comparingInt(Staff::number))
            .collect(Collectors.toMap(Staff::org, Function.identity(), (first, next) -> first));
        for (var unit : units()) {
            db.sql.update("INSERT INTO t_org(org_id,org_name,parent_id,leader) VALUES (?,?,?,?)",
                unit.id(), unit.name() + "（演示）", unit.parent(), leaders.get(unit.id()).name());
        }
        var people = new ArrayList<Person>();
        for (var entry : roster) people.add(createPerson(entry));

        var leads = people.stream().filter(p -> p.staff().role().equals("LEAD")).toList();
        Person lead = leads.getFirst();
        var hrs = people.stream().filter(p -> p.staff().role().equals("HR")).toList();
        Person humanResources = hrs.stream().filter(p -> p.staff().org().equals("320000")).findFirst().orElseThrow();
        var collegeByOrg = people.stream().filter(p -> p.staff().role().equals("COLLEG"))
            .sorted(Comparator.comparingInt(p -> p.staff().number()))
            .collect(Collectors.groupingBy(p -> p.staff().org()));
        var deptByOrg = people.stream().filter(p -> p.staff().role().equals("DEPT"))
            .collect(Collectors.toMap(p -> p.staff().org(), Function.identity()));

        for (var p : people) {
            var s = p.staff();
            var registrar = otherThan(hrs, p);
            employees.recordHire(registrar.id(), p.id(), s.org(), s.post(), s.entry(),
                "DEMO-JOIN-" + s.code(), key(p, "join"), db.hash(s.token()));
            salary(p, registrar.auth());
        }

        assess(people, humanResources, leads, collegeByOrg);
        var byPlan = people.stream().collect(Collectors.groupingBy(p -> p.staff().number() % PLANS.size()));
        for (int index = 0; index < PLANS.size(); index++) {
            var spec = PLANS.get(index);
            var members = byPlan.get(index);
            var draft = new TrainingPlans.Draft(spec.name(), spec.type(), spec.start(), members.stream().map(Person::id).toList());
            long plan = number(plans.draft(humanResources.auth(), draft), "plan_id");
            plans.publish(humanResources.auth(), plan);
            for (var p : members) {
                var registrar = otherThan(hrs, p);
                var reviewer = reviewer(p, collegeByOrg);
                leave(p, deptByOrg.get(p.staff().org()), reviewer, registrar);
                var training = register(p, plan);
                var trip = travel(p, reviewer, registrar, spec.type().equals("04") ? string(training, "biz_id") : null);
                completeTraining(p, registrar, spec, training, trip);
            }
        }
        for (var p : people) move(p, humanResources, lead);
        db.audit(originalHr, "IMPORT", "COURSE_DATA", BATCH,
            db.map("people", people.size(), "organizations", units().size(), "assessment_year", ASSESS_YEAR));
        System.out.println("Course data loaded: " + BATCH + " (" + people.size() + " employees, " + units().size() + " new organizations)");
    }

    private Person createPerson(Staff staff) {
        String id = db.employeeId(staff.entry());
        String token = identity.normalized(staff.token());
        db.sql.update("""
            INSERT INTO t_employee(emp_id,emp_name,id_card,org_id,post_type,post_level,title_code,edu_level,work_date,
                emp_status,phone,birth_date,teacher_type,id_lookup)
            VALUES (?,?,?,?,?,?,?,?,?,'01',?,?,?,?)
            """, id, staff.name(), identity.seal(token), staff.org(), staff.post(), staff.level(), staff.title(),
            staff.education(), staff.work(), staff.phone(), staff.birth(), staff.teacherType(), identity.lookup(token));
        db.sql.update("INSERT INTO t_user(user_id,login_name,pwd_hash,role_code,user_status) VALUES (?,?,?,?,'00')",
            id, id, passwords.encode(demoPassword), staff.role());
        db.sql.update("INSERT INTO t_user_scope(user_id,role_code,scope_mode) VALUES (?,'SELF','SELF')", id);
        switch (staff.role()) {
            case "HR", "LEAD" -> grant(id, staff.role(), "ALL", null);
            case "COLLEG" -> grant(id, "COLLEG", "TREE", staff.org());
            case "DEPT" -> grant(id, "DEPT", "ORG", staff.org());
            default -> { }
        }
        return new Person(staff, id, UsernamePasswordAuthenticationToken.authenticated(id, null, List.of()));
    }

    private void grant(String id, String role, String mode, String org) {
        db.sql.update("INSERT INTO t_user_scope(user_id,role_code,scope_mode,org_scope) VALUES (?,?,?,?)", id, role, mode, org);
    }

    private void salary(Person person, Authentication registrar) {
        int category = Integer.parseInt(person.staff().post());
        int base = switch (category) {
            case 1, 4, 17, 25 -> 9200;
            case 18, 19 -> 6800;
            case 21, 22, 23 -> 4650;
            default -> 5900;
        };
        int number = person.staff().number();
        var amount = BigDecimal.valueOf((base + number % 19 * 180) * 100L + number % 4 * 25L, 2);
        var month = YearMonth.from(SAMPLE_DATE).minusMonths(1).toString();
        var response = exchange.salary(registrar, new Exchange.Salary(key(person, "salary"), person.id(), month, amount));
        state(response.getStatusCode().is2xxSuccessful(), "模拟工资未接收。");
    }

    private void leave(Person p, Person dept, Person college, Person hr) throws IOException {
        int number = p.staff().number();
        int variant = number % 10;
        String type = switch (number % 9) {
            case 0, 1, 2, 3 -> "01";
            case 4, 5 -> "02";
            case 6 -> "03";
            case 7 -> "04";
            default -> "05";
        };
        LocalDate date = (variant == 1 || variant == 2 ? SAMPLE_DATE.plusDays(9) : SAMPLE_DATE.minusDays(145))
            .plusDays(number % 40);
        date = weekday(date);
        LocalDateTime start = date.atTime(8, 0);
        LocalDateTime end = switch (type) {
            case "04" -> date.plusDays(97).atTime(18, 0);
            case "03" -> workday(date, 2).atTime(18, 0);
            case "05" -> workday(date, 4).atTime(18, 0);
            default -> date.atTime(number % 2 == 0 ? 12 : 18, 0);
        };
        String reason = switch (type) {
            case "02" -> "因近期身体不适需按医嘱就诊并短时休养。";
            case "03" -> "因办理婚事及相关家庭事务申请婚假。";
            case "04" -> "因生育及产后恢复安排申请产假。";
            case "05" -> "因暑期探望异地亲属并处理家庭事务申请探亲假。";
            default -> "因需办理家庭事务并已与同事交接工作，申请事假。";
        };
        var row = draft(p.auth(), p, "LEAVE", db.map("leaveType", type, "startTime", start.toString(), "endTime", end.toString(), "reason", reason));
        if (!type.equals("01")) proof(p.auth(), row, "请假申请说明");
        row = action(p.auth(), row, "SUBMIT", null, Map.of());
        var handler = switch (string(row, "current_node")) { case "DEPT" -> dept; case "COLLEG" -> college; default -> hr; };
        if (variant == 1) return;
        if (variant == 4) {
            action(handler.auth(), row, "RETURN", "请补充本次申请期间的工作交接安排。", Map.of());
            return;
        }
        if (variant == 6) {
            action(handler.auth(), row, "REJECT", "本次申请事项需在调整工作安排后另行提交。", Map.of());
            return;
        }
        if (variant == 8) {
            action(p.auth(), row, "CANCEL", null, Map.of());
            return;
        }
        row = action(handler.auth(), row, "APPROVE", "已核对请假事由和工作交接安排。", Map.of());
        if (variant == 2) return;
        row = action(p.auth(), row, "CLOSE_REQUEST", null, Map.of("actualEnd", end.toString()));
        proof(p.auth(), row, "返岗确认");
        if (variant != 7) action(handler.auth(), row, "CLOSE_VERIFY", "已核验实际返岗时间，办理销假。", Map.of());
    }

    private LocalDate weekday(LocalDate date) {
        return switch (date.getDayOfWeek()) { case SATURDAY -> date.plusDays(2); case SUNDAY -> date.plusDays(1); default -> date; };
    }

    private LocalDate workday(LocalDate start, int count) {
        LocalDate date = start;
        for (int index = 0; index < count; index++) date = weekday(date.plusDays(1));
        return date;
    }

    private Map<String, Object> register(Person p, long plan) {
        var row = draft(p.auth(), p, "TRAINING", db.map("planId", String.valueOf(plan)));
        return action(p.auth(), row, "SUBMIT", null, Map.of());
    }

    private Trip travel(Person p, Person college, Person hr, String trainingId) throws IOException {
        int variant = p.staff().number() % 10;
        String category = trainingId != null ? "03"
            : p.staff().teacherType() != null && p.staff().number() % 3 == 0 ? "01" : "02";
        var places = List.of("新加坡", "日本", "德国", "法国", "加拿大", "英国", "澳大利亚", "韩国", "中国香港", "中国澳门");
        String country = places.get((p.staff().number() / 3) % places.size());
        LocalDate start = switch (variant) {
            case 1, 2 -> SAMPLE_DATE.plusDays(14);
            case 3 -> SAMPLE_DATE.minusDays(7);
            default -> category.equals("01") ? LocalDate.of(2026, 3, 2).plusDays(p.staff().number() % 18)
                : PLANS.get(5).start().plusDays(p.staff().number() % 12);
        };
        LocalDate end = switch (category) {
            case "01" -> start.plusMonths(6 + p.staff().number() % 4);
            case "02" -> start.plusDays(4 + p.staff().number() % 17);
            default -> start.plusDays(6 + p.staff().number() % 7);
        };
        var row = draft(p.auth(), p, "ABROAD", db.map("abroadType", category, "country", country,
            "startDate", start.toString(), "endDate", end.toString(), "trainingId", trainingId));
        proof(p.auth(), row, "模拟交流邀请与计划");
        row = action(p.auth(), row, "SUBMIT", null, Map.of());
        if (variant == 1) return new Trip("SUBMIT", null);
        if (variant == 5) {
            action(college.auth(), row, "RETURN", "请在出访计划中补充交流单位和校内联系人。", Map.of());
            return new Trip("RETURN", null);
        }
        if (variant == 8) {
            action(p.auth(), row, "CANCEL", null, Map.of());
            return new Trip("CANCEL", null);
        }
        row = action(college.auth(), row, "APPROVE", "学院初审已核对交流邀请与计划。", Map.of());
        row = action(hr.auth(), row, "APPROVE", "人事已核对出访安排，同意办理模拟批件。", Map.of());
        row = action(hr.auth(), row, "CONFIRM_PERMIT", "已确认模拟外事批件。", Map.of("approvalDoc", "DEMO-CG-2026-" + p.staff().code()));
        if (variant == 2) return new Trip("APPR", null);
        row = action(hr.auth(), row, "DEPART", null, Map.of("departDate", start.toString()));
        if (variant == 3 || end.isAfter(SAMPLE_DATE)) return new Trip("OUT", null);
        proof(p.auth(), row, "模拟归国确认");
        action(hr.auth(), row, "BACK", null, Map.of("backDate", end.toString()));
        return new Trip("BACK", end);
    }

    private void completeTraining(Person p, Person hr, Plan spec, Map<String, Object> row, Trip trip) throws IOException {
        if (spec.hours() == 0 || p.staff().number() % 9 == 0) return;
        LocalDate finish = spec.start().plusDays(spec.type().equals("06") ? 110 : 5);
        if (spec.type().equals("04")) {
            if (!trip.status().equals("BACK")) return;
            finish = trip.back();
        }
        proof(p.auth(), row, "模拟培训结业证明");
        action(hr.auth(), row, "VERIFY", "已核验课程演示结业凭证与学时。",
            db.map("finishDate", finish.toString(), "hours", BigDecimal.valueOf(spec.hours() * 2L + p.staff().number() % 4).divide(BigDecimal.TWO)));
    }

    private void assess(List<Person> people, Person hr, List<Person> leads, Map<String, List<Person>> collegeByOrg) {
        var participants = people.stream().filter(p -> p.staff().entry().getYear() <= Integer.parseInt(ASSESS_YEAR)).toList();
        for (var p : participants) {
            var metrics = p.staff().teacherType() == null ? List.of("ATTEND", "DUTY") : List.of("TEACH", "RESEARCH", "SERVICE");
            int seed = p.staff().number();
            int base = seed % 31 == 0 ? 52 : seed % 19 == 0 ? 63 : 74 + (seed * 13) % 23;
            for (int index = 0; index < metrics.size(); index++) {
                String metric = metrics.get(index);
                var value = BigDecimal.valueOf(base * 100L + (index - 1) * 200L + seed % 5 * 25L, 2);
                String source = key(p, ASSESS_YEAR + "-" + metric);
                var receipt = exchange.source(hr.auth(), new Exchange.Source(source, p.id(), ASSESS_YEAR, metric, value, source, 1, null));
                state(receipt.getStatusCode().is2xxSuccessful(), "模拟考核来源未接收。");
            }
        }
        var members = participants.stream().map(p -> new AssessmentScores.Member(p.id(), null)).toList();
        var batch = scores.batch(hr.auth(), new AssessmentScores.Batch(ASSESS_YEAR, ROOT, members, null));
        long batchId = number(batch, "batch_id");
        var calculation = scores.calculate(hr.auth(), batchId);
        state(integer(calculation, "calculated") == participants.size(), "存在未计算的课程演示考核结果。");
        var byId = participants.stream().collect(Collectors.toMap(Person::id, Function.identity()));
        var results = db.rows("SELECT result_id,emp_id,total_score,quota_org_id FROM t_assess_result WHERE batch_id=? ORDER BY total_score DESC,result_id", batchId);
        var rule = assessments.get(hr.auth(), integer(results.getFirst(), "result_id"));
        var thresholds = db.json.valueToTree(rule.get("rule")).path("payload");
        var aRemaining = db.rows("SELECT org_id,quota_a FROM t_assess_quota WHERE assess_year=?",ASSESS_YEAR).stream()
            .collect(Collectors.toMap(r -> string(r,"org_id"),r -> integer(r,"quota_a")));
        for (var result : results) {
            var p = byId.get(string(result, "emp_id"));
            Person proposer = reviewer(p, collegeByOrg);
            int id = integer(result, "result_id");
            var total = decimal(result.get("total_score"), "综合得分");
            String grade;
            String scope=string(result,"quota_org_id");
            if (aRemaining.getOrDefault(scope,0) > 0 && total.compareTo(thresholds.path("a").decimalValue()) >= 0) {
                grade = "A";
                aRemaining.compute(scope,(k,v) -> v-1);
            } else if (total.compareTo(thresholds.path("b").decimalValue()) >= 0) grade = "B";
            else if (total.compareTo(thresholds.path("c").decimalValue()) >= 0) grade = "C";
            else grade = "D";
            var row = scoreAction(p.auth(), p, id, 1, "CONFIRM", null, null);
            row = scoreAction(proposer.auth(), p, id, integer(row, "expected_version"), "PROPOSE", "已按岗位考核口径核验数据，提交演示评议。", grade);
            scoreAction(otherThan(leads, p).auth(), p, id, integer(row, "expected_version"), "APPROVE", "已按同年度同学院名额及评议结果审定。", grade);
        }
        for (var result : results) {
            var p = byId.get(string(result, "emp_id"));
            Person publisher = p.id().equals(hr.id()) ? people.stream().filter(candidate -> candidate.staff().role().equals("HR")
                && !candidate.id().equals(p.id())).findFirst().orElseThrow() : hr;
            int id = integer(result, "result_id");
            var row = scoreAction(publisher.auth(), p, id, 4, "PUBLISH", null, null);
            if (p.staff().number() % 7 != 0) scoreAction(publisher.auth(), p, id, integer(row, "expected_version"), "ARCHIVE", null, null);
        }
    }

    private Map<String, Object> scoreAction(Authentication auth, Person p, int id, int version, String name, String opinion, String grade) {
        return assessments.action(auth, id, new Assessments.Action(name, version, key(p, "assess-" + name),
            opinion, grade, grade == null ? null : true, grade == null ? null : false, grade == null ? null : true));
    }

    private void move(Person p, Person hr, Person lead) throws IOException {
        String type = p.staff().movement();
        if (type == null) return;
        LocalDate effect = switch (type) {
            case "EXIT", "RETIRE" -> db.count("SELECT COUNT(*) FROM t_abroad WHERE emp_id=? AND apply_status IN ('APPR','OUT','SUBMIT')",p.id()) > 0
                ? SAMPLE_DATE.plusDays(90) : SAMPLE_DATE.minusDays(p.staff().number() % 16);
            default -> SAMPLE_DATE.plusDays(20 + p.staff().number() % 22);
        };
        if (type.equals("REHIRE")) movement(p, hr, lead, "RETIRE", SAMPLE_DATE.minusDays(10));
        movement(p, hr, lead, type, effect);
    }

    private void movement(Person p, Person hr, Person lead, String type, LocalDate effect) throws IOException {
        String reason = switch (type) {
            case "EXIT" -> "个人发展安排，劳动关系按批准日期终止。";
            case "RETIRE" -> "达到退休条件并完成离岗交接。";
            case "EXTEND" -> "因课程与科研项目延续，经批准延后退休。";
            case "REHIRE" -> "退休后按专项岗位需要办理返聘。";
            default -> "根据岗位任务调整至同院内其他岗位。";
        };
        var payload = db.map("moveType", type, "effectDate", effect.toString(), "reason", reason);
        if (List.of("EXIT", "RETIRE").contains(type)) {
            payload.put("handover", "1");
            payload.put("assets", "01");
        }
        if (List.of("POST", "REHIRE").contains(type)) {
            payload.put("targetOrg", p.staff().org());
            payload.put("targetPost", type.equals("POST") ? "03" : p.staff().post());
            if (type.equals("REHIRE") && p.staff().teacherType() != null) payload.put("targetTeacherType", p.staff().teacherType());
        }
        var row = cases.draft(hr.auth(), new Cases.Draft("MOVE", p.id(), payload, key(p, "MOVE-" + type)));
        if (List.of("EXIT", "RETIRE").contains(type)) proof(hr.auth(), row, "模拟离岗交接与资产归还凭证");
        row = action(hr.auth(), row, "SUBMIT", null, Map.of());
        row = action(lead.auth(), row, "APPROVE", "已复核异动事由和生效日期。", Map.of());
        if (!effect.isAfter(db.today())) state(operations.apply(number(row, "case_id"), hr.id()), "课程样本异动未生效。");
    }

    private Person otherThan(List<Person> options, Person target) {
        return options.stream().filter(p -> !p.id().equals(target.id())).findFirst().orElseThrow();
    }

    private Person reviewer(Person p, Map<String, List<Person>> colleges) {
        String org = p.staff().org();
        String root = org.equals(ROOT) ? ROOT : org.substring(0, 2) + "0000";
        return colleges.getOrDefault(root, List.of()).stream().filter(candidate -> !candidate.id().equals(p.id())).findFirst()
            .orElseGet(() -> otherThan(colleges.get(ROOT), p));
    }

    private Map<String, Object> draft(Authentication auth, Person p, String type, Map<String, Object> payload) {
        return cases.draft(auth, new Cases.Draft(type, p.id(), payload, key(p, type)));
    }

    private Map<String, Object> action(Authentication auth, Map<String, Object> row, String action, String opinion, Map<String, Object> data) {
        return cases.action(auth, number(row, "case_id"), new Cases.Action(action, opinion,
            integer(row, "expected_version"), string(row, "biz_id") + "-" + action + "-" + integer(row,"expected_version"), data));
    }

    private void proof(Authentication auth, Map<String, Object> row, String label) throws IOException {
        String document = "课程虚构证明\n单号 " + row.get("biz_id") + "\n事项 " + label + "\n本材料用于课程演示。\n";
        attachments.store(auth, number(row, "case_id"), label + ".txt", document.getBytes(StandardCharsets.UTF_8));
    }

    private String key(Person p, String action) {
        return BATCH + "-" + p.staff().code() + "-" + action.toLowerCase(Locale.ROOT);
    }
}
