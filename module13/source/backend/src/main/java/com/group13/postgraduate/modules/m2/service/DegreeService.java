package com.group13.postgraduate.modules.m2.service;

import java.util.*;
import com.group13.postgraduate.modules.m1.repository.SupervisorIdentityDirectory;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import javax.sql.DataSource;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Profile("auth-mysql & cloud-mysql")
public class DegreeService {
    private final JdbcTemplate db, accounts;
    private final CurrentUserService users;
    private final ConfirmedSupervisorSource confirmed;
    private final SupervisorIdentityDirectory directory;
    private final TransactionTemplate tx;

    public DegreeService(@Qualifier("businessJdbcTemplate") JdbcTemplate db,
            @Qualifier("businessDataSource") DataSource business, @Qualifier("accountDataSource") DataSource auth,
            CurrentUserService users, ConfirmedSupervisorSource confirmed, SupervisorIdentityDirectory directory) {
        this.db = db;
        this.accounts = new JdbcTemplate(auth);
        this.users = users;
        this.confirmed = confirmed;
        this.directory = directory;
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(business));
    }

    record Thesis(String id, String title, String student, String stage, String attachment, String application, String recommendedBatch, String evaluationBatch, String myTask, String studentName) {
        Thesis forTeacher(String task, String name) { return new Thesis(id,title,student,stage,attachment,application,recommendedBatch,evaluationBatch,task,name); }
    }
    private static final String CASES = "SELECT thesis_id,case_title,student_id,stage,attachment_id,application_id, (SELECT rec.batch_code FROM grad_m2_thesis_submission sub JOIN grad_m2_recommendation rec USING(application_id,round_no) WHERE sub.attachment_id=grad_thesis_case.attachment_id AND sub.thesis_id=grad_thesis_case.thesis_id LIMIT 1), (SELECT c.assessment_batch_code FROM grad_m2_candidate_case c WHERE c.thesis_id=grad_thesis_case.thesis_id AND c.material_attachment_id IS NOT NULL LIMIT 1) FROM grad_thesis_case";
    private static final org.springframework.jdbc.core.RowMapper<Thesis> ROW = (r,n) ->
        new Thesis(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),r.getString(7),r.getString(8),null,null);
    private static String id() { return UUID.randomUUID().toString().replace("-",""); }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST,"INVALID_DEGREE_INPUT",message); }
    private static String field(Map<String,String> data,String key,int max) {
        String value = data.get(key);
        if (value == null || value.isBlank() || value.strip().length() > max) throw invalid("字段缺失或超长：" + key);
        return value.strip();
    }
    private static int number(Map<String,String> data,String key,int max) {
        try {
            int value = Integer.parseInt(field(data,key,8));
            if (value >= 0 && value <= max) return value;
        } catch (NumberFormatException ignored) {}
        throw invalid("数值超出允许范围：" + key);
    }
    private static java.math.BigDecimal score(Map<String,String> data,String key) {
        String value = field(data,key,8);
        if (!value.matches("[0-9]{1,3}(\\.[0-9]{1,2})?")) throw invalid("成绩须为 0 至 100，最多两位小数");
        var points = new java.math.BigDecimal(value);
        if (points.compareTo(java.math.BigDecimal.valueOf(100))>0) throw invalid("成绩须为 0 至 100");
        return points;
    }
    private static LocalDateTime date(Map<String,String> data,String key) {
        try { return LocalDateTime.parse(field(data,key,30)); }
        catch (DateTimeParseException ex) { throw invalid("日期时间无效"); }
    }
    private Thesis find(String id,boolean lock) {
        return db.query(CASES + " WHERE thesis_id=?" + (lock ? " FOR UPDATE" : ""),ROW,id)
            .stream().findFirst().orElseThrow(ApiException::notFound);
    }
    public record Advisor(String teacherId,String name,String message) {}
    private Advisor advisor(String student) {
        Optional<String> teacher=confirmed.findForStudent(student);
        if (teacher.isEmpty()) {
            try { teacher=directory.legacyTeacher(student); }
            catch (ApiException e) {
                if (!"SUPERVISOR_RELATION_CONFLICT".equals(e.code())) throw e;
                return new Advisor(null,null,"培养系统中有多条有效指导关系，请联系管理员核对。");
            }
        }
        if (teacher.isEmpty()) return new Advisor(null,null,"尚未确定导师，请先在培养管理中完成导师选择与确认。");
        return accounts.query("SELECT business_id,display_name FROM scaffold_auth_account WHERE business_id=? AND role='TEACHER' AND enabled=TRUE",
            (r,i)->new Advisor(r.getString(1),r.getString(2),null),teacher.get()).stream().findFirst()
            .orElse(new Advisor(null,null,"培养系统中的导师账号不可用，请联系管理员核对。"));
    }
    public Advisor myAdvisor() {
        var u=users.current();
        if (u.role()!=Role.STUDENT) throw ApiException.forbidden();
        return advisor(u.businessId());
    }
    private void requireAdvisor(String student,Map<String,String> input) {
        var selected=advisor(student);
        if (selected.teacherId()==null) throw invalid(selected.message());
        if (input.containsKey("expectedAdvisor") && !selected.teacherId().equals(input.get("expectedAdvisor")))
            throw new ApiException(HttpStatus.CONFLICT,"STALE_STAGE","导师关系已更新，请刷新并重新核对接收人");
    }
    private boolean supervisor(CurrentUser u, Thesis t) {
        return u.businessId().equals(advisor(t.student()).teacherId());
    }
    private boolean reviewer(CurrentUser u, Thesis t) {
        return db.queryForObject("SELECT COUNT(*) FROM grad_thesis_review WHERE thesis_id=? AND expert_user_id=? AND result IS NULL",
            Integer.class,t.id(),u.userId()) > 0;
    }
    private boolean visible(CurrentUser u,Thesis t) {
        return switch(u.role()) {
            case STUDENT -> u.businessId().equals(t.student());
            case TEACHER -> supervisor(u,t) || reviewer(u,t);
            case ADMIN -> accounts.query("SELECT unit_id,batch_id FROM scaffold_auth_account WHERE business_id=? AND role='STUDENT' AND enabled=TRUE AND unit_id IS NOT NULL AND batch_id IS NOT NULL",
                (r,n) -> new ManagementScope(BusinessModule.M2,r.getString(1),r.getString(2)),t.student())
                .stream().anyMatch(u.managementScopes()::contains);
        };
    }
    private boolean allowed(CurrentUser u,Thesis t,DegreeStep s) {
        if (!s.from.equals(t.stage()) || s.role != u.role()) return false;
        if (s == DegreeStep.REVIEW) return reviewer(u,t);
        if (s == DegreeStep.CATEGORY) return category(t) == null || awardDate(t)==null;
        if (s == DegreeStep.NOMINATE) return t.evaluationBatch()==null;
        if (s == DegreeStep.VOTE) return t.evaluationBatch()!=null;
        return u.role() != Role.TEACHER || supervisor(u,t);
    }
    private Map<String,String> studentNames(List<String> ids) {
        if (ids.isEmpty()) return Map.of();
        var names=new HashMap<String,String>();
        new NamedParameterJdbcTemplate(accounts).query("""
            SELECT business_id,display_name FROM scaffold_auth_account
            WHERE role='STUDENT' AND business_id IN (:ids)
            """, Map.of("ids",new HashSet<>(ids)), rs -> {
                names.put(rs.getString("business_id"),rs.getString("display_name"));
            });
        return names;
    }
    public List<Thesis> list() {
        var u = users.current();
        var rows = u.role()==Role.STUDENT ? db.query(CASES+" WHERE thesis_id=(SELECT thesis_id FROM grad_m2_student_thesis WHERE student_id=?)",ROW,u.businessId())
            : db.query(CASES+" ORDER BY case_title,thesis_id",ROW);
        if (u.role()!=Role.TEACHER) return rows.stream().filter(t -> visible(u,t)).toList();
        var visible=new ArrayList<Thesis>();
        for (var t:rows) {
            boolean mine=supervisor(u,t), assigned=reviewer(u,t);
            if (!mine && !assigned) continue;
            String task=Arrays.stream(DegreeStep.values()).filter(step->step.role==Role.TEACHER && step.from.equals(t.stage()))
                .filter(step->step==DegreeStep.REVIEW ? assigned : mine).map(step->step==DegreeStep.REVIEW ? "专家评阅" : "导师审核").findFirst().orElse(null);
            if (task!=null) visible.add(t.forTeacher(task,null));
        }
        var names=studentNames(visible.stream().filter(t->"导师审核".equals(t.myTask())).map(Thesis::student).toList());
        return visible.stream().map(t->"导师审核".equals(t.myTask()) ? t.forTeacher(t.myTask(),names.get(t.student())) : t).toList();
    }
    public record Handled(String id, String title, String student, String stage, String task, String label, String note, LocalDateTime handledAt, String studentName) {
        Handled withName(String name) { return new Handled(id,title,student,stage,task,label,note,handledAt,name); }
    }
    public List<Handled> handled() {
        var user=users.current();
        if (user.role()!=Role.TEACHER) throw ApiException.forbidden();
        var rows=db.query("""
            SELECT a.action_id,t.case_title,t.student_id,a.action_code,a.opinion,a.created_at
            FROM grad_m2_action a JOIN grad_thesis_case t USING(thesis_id)
            WHERE a.operator_id=? AND a.action_code IN ('MASTER_OK','MASTER_BACK','RECOMMEND','RECOMMEND_BACK','REVIEW','VERIFY','ADVISE','ADVISE_BACK')
            ORDER BY a.created_at DESC,a.action_id DESC
            """,(r,i)->{
                DegreeStep step=DegreeStep.valueOf(r.getString(4));
                return new Handled(r.getString(1),r.getString(2),r.getString(3),step.from,
                    step==DegreeStep.REVIEW ? "专家评阅" : "导师审核",step.label,r.getString(5),r.getTimestamp(6).toLocalDateTime(),null);
            },user.userId());
        var names=studentNames(rows.stream().filter(r->"导师审核".equals(r.task())).map(Handled::student).toList());
        return rows.stream().map(r->"导师审核".equals(r.task()) ? r.withName(names.get(r.student())) : r).toList();
    }
    public Map<String,Object> detail(String key) {
        return tx.execute(status -> {
            var result = new LinkedHashMap<>(readDetail(key));
            var t=(Thesis)result.get("thesis");
            String sql="SELECT file_id,file_name,size_bytes,submitted_at,purpose FROM grad_m2_submission_file WHERE thesis_id=?";
            var u=users.current();
            boolean reviewing=u.role()==Role.TEACHER && reviewer(u,t);
            var files=reviewing
                ? db.queryForList(sql+" AND file_id=?",key,t.attachment())
                : db.queryForList(sql+" ORDER BY submitted_at DESC,file_id",key);
            result.put("files",files);
            result.put("forms",forms(key,reviewing ? t.attachment() : null));
            if (!reviewing) {
                if (u.role()==Role.TEACHER) {
                    var name=studentNames(List.of(t.student())).get(t.student());
                    result.put("thesis",t.forTeacher(t.myTask(),name));
                }
                result.put("advisor",advisor(t.student()));
                result.put("masterAssessment",masterApproved(key) && defense(t)==null);
                result.put("predefenses",db.queryForList("SELECT round_no,conclusion,opinion,attachment_id,recorded_at,defense_at,predefense_venue,(SELECT GROUP_CONCAT(predefense_expert_user_id ORDER BY predefense_expert_user_id SEPARATOR '、') FROM grad_m2_predefense_expert e WHERE e.predefense_id=p.predefense_id) AS panel FROM grad_m2_predefense p WHERE thesis_id=? ORDER BY round_no DESC",key));
            }
            return result;
        });
    }
    private int version(String key) {
        return count("SELECT COUNT(*) FROM grad_m2_action WHERE thesis_id=?",key);
    }
    private Map<String,Object> readDetail(String key) {
        var u=users.current();
        var t=find(key,false);
        if (!visible(u,t)) throw ApiException.forbidden();
        var actions=Arrays.stream(DegreeStep.values()).filter(s -> allowed(u,t,s))
            .map(s -> Map.of("code",s.name(),"label",s.label)).toList();
        // 独立评阅期间只发放论文材料及本人可执行的操作。
        if (actions.stream().anyMatch(a -> a.get("code").equals("REVIEW"))) {
            return Map.of("version",version(key),"thesis",t,"actions",actions,"history",List.of(),"material",Map.of(),
                "responses",List.of(),"sources",List.of(),"reviews",List.of(),"votes",List.of());
        }
        var history=db.queryForList("SELECT stage_after,opinion,created_at FROM grad_m2_action WHERE thesis_id=? ORDER BY created_at,action_id",key);
        Map<String,Object> material=new LinkedHashMap<>();
        var reviews=db.queryForList("SELECT review_id,review_round,expert_group_code,(SELECT evidence FROM grad_m2_expert_check ec WHERE ec.thesis_id=grad_thesis_review.thesis_id AND ec.review_round=grad_thesis_review.review_round) AS assignment_evidence,total_score,opinion,result,conclusion_attachment_id FROM grad_thesis_review WHERE thesis_id=? AND result IS NOT NULL ORDER BY review_round DESC,reviewed_at DESC,review_id",key);
        append(material,"SELECT training_evidence AS 培养完成核验依据,credit_evidence AS 学分核验依据 FROM grad_m2_qualification WHERE thesis_id=?",key);
        append(material,"SELECT a.award_date AS 授予日期 FROM grad_m2_award_date a JOIN grad_m2_decision_case g USING(degree_decision_id) WHERE g.thesis_id=?",key);
        append(material,"SELECT venue AS 答辩地点,defense_at AS 答辩时间,assessment_score AS 答辩成绩,result AS 答辩结论 FROM grad_defense_record WHERE thesis_id=?",key);
        for (var review : reviews) {
            if (u.role()!=Role.ADMIN) review.remove("assignment_evidence");
            review.put("items", db.queryForList("SELECT item_id,item_code,score,opinion FROM grad_m2_review_item WHERE review_id=? ORDER BY item_code",review.get("review_id")));
        }
        var members=db.queryForList("SELECT committee_user_id,duty_code FROM grad_m2_defense_committee c JOIN grad_defense_record d USING(defense_id) WHERE d.thesis_id=? ORDER BY committee_user_id",key);
        if (!members.isEmpty()) {
            var names=new ArrayList<String>();
            for (var row : members) {
                String member=(String)row.get("committee_user_id");
                String name=accounts.query("SELECT display_name FROM scaffold_auth_account WHERE user_id=?", (rs,i)->rs.getString(1), member).stream().findFirst().orElse(member);
                names.add(row.get("duty_code")==null ? name : name+"（"+row.get("duty_code")+"）");
            }
            material.put("答辩委员",String.join("、",names));
        }
        append(material,"SELECT c.degree_category_code AS 学位类别 FROM grad_m2_candidate_case c LEFT JOIN grad_m2_meeting_vote v USING(candidate_id) WHERE c.thesis_id=? ORDER BY (v.decision='同意授予') DESC LIMIT 1",key);
        var votes=db.queryForList("""
            SELECT v.vote_id,m.meeting_session_no,m.meeting_at,m.expected_count,m.actual_count,v.agree_count,v.against_count,v.abstain_count,v.decision
            FROM grad_m2_meeting_vote v JOIN grad_m2_meeting m ON m.meeting_id=v.meeting_id
            JOIN grad_m2_candidate_case c ON c.candidate_id=v.candidate_id WHERE c.thesis_id=?
            ORDER BY m.meeting_at DESC,v.vote_id
            """,key);
        append(material,"SELECT g.decision AS 授位决定,g.document_attachment_id AS 决定文件,g.decided_at AS 决定时间 FROM grad_m2_decision_case g WHERE g.thesis_id=?",key);
        append(material,"SELECT JSON_UNQUOTE(JSON_EXTRACT(r.payload,'$.\"申报内容\"')) AS 报盘填报内容,JSON_UNQUOTE(r.payload->'$.\"学号\"') AS 报盘学号,JSON_UNQUOTE(r.payload->'$.\"学位类别\"') AS 报盘学位类别,JSON_UNQUOTE(r.payload->'$.\"授予日期\"') AS 报盘授予日期 FROM grad_m2_reporting r JOIN grad_m2_decision_case g ON g.degree_decision_id=r.degree_decision_id WHERE g.thesis_id=?",key);
        var responses=db.queryForList("SELECT r.version_no,f.file_id AS feedback_file_id,s.source_opinion_locator,s.change_location,s.response_text FROM grad_m2_revision_response s JOIN grad_m2_revision r ON r.revision_id=s.revision_id LEFT JOIN grad_m2_revision_feedback_file f ON f.revision_id=r.revision_id WHERE r.thesis_id=? ORDER BY r.round_no,s.response_id",key);
        var submissions=db.queryForList("""
            SELECT s.round_no,s.submitted_at,JSON_UNQUOTE(s.submitted_snapshot->'$."学号"') AS report_student,JSON_UNQUOTE(s.submitted_snapshot->'$."学位类别"') AS report_category,JSON_UNQUOTE(s.submitted_snapshot->'$."授予日期"') AS award_date,JSON_UNQUOTE(JSON_EXTRACT(s.submitted_snapshot,'$."申报内容"')) AS content,
                   a.action_code,a.opinion
            FROM grad_m2_reporting_submission s JOIN grad_m2_reporting r ON r.report_id=s.report_id
            JOIN grad_m2_decision_case g ON g.degree_decision_id=r.degree_decision_id
            LEFT JOIN grad_m2_action a ON a.action_id=s.confirmation_approval_id
            WHERE g.thesis_id=? ORDER BY s.round_no DESC
            """,key);
        return Map.of("submissions",submissions,"version",version(key),"reviews",reviews,"votes",votes,"responses",responses,"thesis",t,"actions",actions,"history",history,"material",material,"sources",
            db.queryForList("SELECT i.item_id AS id,CONCAT(i.item_code,' · ',i.opinion) AS opinion FROM grad_m2_review_item i JOIN grad_thesis_review r USING(review_id) WHERE r.thesis_id=? UNION ALL SELECT review_id,opinion FROM grad_thesis_review WHERE thesis_id=? AND result IS NOT NULL UNION ALL SELECT defense_id,modification_opinion FROM grad_defense_record WHERE thesis_id=? AND result IS NOT NULL",key,key,key));
    }
    private void append(Map<String,Object> result,String sql,String key) {
        db.queryForList(sql,key).forEach(row -> row.forEach((k,v) -> { if (v!=null) result.put(k,v); }));
    }
    private void storeFile(String key,String fileId,String purpose,String user,DegreeFile file) {
        db.update("INSERT INTO grad_m2_submission_file(file_id,thesis_id,purpose,file_name,media_type,size_bytes,sha256,submitted_by,file_content) VALUES(?,?,?,?,?,?,?,?,?)",
            fileId,key,purpose,file.name(),file.type(),file.bytes().length,file.digest(),user,file.bytes());
    }
    public DegreeFile download(String key,String fileId) {
        var t=find(key,false);
        var u=users.current();
        if (!visible(u,t) || (u.role()==Role.TEACHER && reviewer(u,t) && !fileId.equals(t.attachment()))) throw ApiException.forbidden();
        return db.query("SELECT file_name,media_type,file_content FROM grad_m2_submission_file WHERE thesis_id=? AND file_id=?",
            (r,n)->new DegreeFile(r.getString(1),r.getString(2),r.getBytes(3)),key,fileId).stream().findFirst().orElseThrow(ApiException::notFound);
    }
    public Map<String,Object> draft(String scope,Map<String,String> data) {
        var u=users.current();
        if (u.role()!=Role.STUDENT) throw ApiException.forbidden();
        if (!scope.matches("CREATE|[a-fA-F0-9]{32}:(SUBMIT|APPLY|RESUBMIT):[0-9]+")) throw invalid("申请草稿标识无效");
        if (data!=null) {
            var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
            var fields=new LinkedHashMap<String,String>();
            for (String k:List.of("title","titleEn","type","source","keywords","level","note"))
                if (data.containsKey(k)) fields.put(k,fieldOrEmpty(data,k));
            try {
                String body=mapper.writeValueAsString(fields);
                db.update("INSERT INTO grad_m2_form_draft(student_id,scope_key,form_data) VALUES(?,?,?) ON DUPLICATE KEY UPDATE form_data=?,saved_at=NOW(6)",
                    u.businessId(),scope,body,body);
            } catch(com.fasterxml.jackson.core.JsonProcessingException e) { throw invalid("申请草稿无法保存"); }
        }
        return db.queryForList("SELECT CAST(form_data AS CHAR CHARACTER SET utf8mb4) AS body,saved_at FROM grad_m2_form_draft WHERE student_id=? AND scope_key=? AND JSON_LENGTH(form_data)>0",
            u.businessId(),scope).stream().findFirst().orElse(Map.of());
    }
    private static String fieldOrEmpty(Map<String,String> data,String key) {
        String value=Objects.toString(data.get(key),"");
        if (value.length()>16000) throw invalid("草稿内容过长");
        return value;
    }
    private List<Map<String,Object>> forms(String key, String fileFilter) {
        var sql="""
            SELECT s.application_id,s.round_no,s.attachment_id,s.submitted_at,s.title_en,
                   s.thesis_type_code,s.topic_source_code,h.title_zh,h.degree_level,h.form_kind,h.supplement_id,rec.batch_code,rec.opinion AS recommendation,rec.recommended_by,rec.recommended_at
            FROM grad_m2_thesis_submission s LEFT JOIN grad_m2_form_header h
            ON h.application_id=s.application_id AND h.round_no=s.round_no LEFT JOIN grad_m2_recommendation rec ON rec.application_id=s.application_id AND rec.round_no=s.round_no WHERE s.thesis_id=?
            """;
        var order=" ORDER BY COALESCE(h.filed_at,s.submitted_at) DESC,s.round_no DESC,s.application_id";
        var rows=fileFilter==null ? db.queryForList(sql+order,key)
                : db.queryForList(sql+" AND s.attachment_id=?"+order,key,fileFilter);
        for (var row:rows) {
            if (fileFilter!=null) row.keySet().removeAll(List.of("batch_code","recommendation","recommended_by","recommended_at"));
            if (fileFilter==null) row.put("supplement_ids",db.queryForList("SELECT file_id FROM grad_m2_application_attachment WHERE application_id=? AND round_no=? ORDER BY position_no",String.class,row.get("application_id"),row.get("round_no")));
            row.put("keywords",db.queryForList("SELECT keyword FROM grad_m2_thesis_keyword WHERE application_id=? AND round_no=? ORDER BY keyword_no",
            String.class,row.get("application_id"),row.get("round_no")));
        }
        return rows;
    }
    private static void checkMaterialSize(MultipartFile main,List<MultipartFile> supplement) {
        if (supplement.size()>6) throw invalid("每轮申请最多上传 6 份补充材料");
        long total=supplement.stream().mapToLong(MultipartFile::getSize).sum();
        if (main!=null && main.getSize()+total>5*1024*1024)
            throw invalid("论文和补充材料合计最大 5 MB");
    }
    private void saveForm(Thesis t,String kind,String attachment,Map<String,String> data,List<MultipartFile> supplement,String user) {
        String title=field(data,"title",500), type=field(data,"type",100), source=field(data,"source",100);
        String english=Objects.toString(data.get("titleEn"),"").strip();
        if (english.length()>500) throw invalid("英文题目最多 500 字符");
        String application=kind.equals("正式送审") ? t.application() :
            db.query("SELECT h.application_id FROM grad_m2_form_header h JOIN grad_m2_thesis_submission s USING(application_id,round_no) WHERE s.thesis_id=? AND h.form_kind=? LIMIT 1",
                (r,n)->r.getString(1),t.id(),kind).stream().findFirst().orElseGet(DegreeService::id);
        int round=count("SELECT COALESCE(MAX(round_no),0)+1 FROM grad_m2_thesis_submission WHERE application_id=?",application);
        db.update("INSERT INTO grad_m2_thesis_submission(application_id,round_no,attachment_id,submitted_at,thesis_id,thesis_type_code,topic_source_code,title_en) VALUES(?,?,?,NOW(6),?,?,?,?)",
            application,round,attachment,t.id(),type,source,english.isEmpty()?null:english);
        var words=Arrays.stream(Objects.toString(data.get("keywords"),"").split("[,，;；\n]")).map(String::strip).filter(w->!w.isEmpty()).toList();
        if (words.isEmpty()) throw invalid("请填写论文关键词");
        int pos=0;
        for (String word:words) {
            if (word.length()>200) throw invalid("单个关键词最多 200 字符");
            try { db.update("INSERT INTO grad_m2_thesis_keyword(application_id,round_no,keyword_no,keyword) VALUES(?,?,?,?)",application,round,++pos,word); }
            catch(org.springframework.dao.DuplicateKeyException e) { throw invalid("同一轮申请中关键词不能重复"); }
        }
        String level;
        if ("草稿审核".equals(kind) && data.containsKey("level")) {
            level=field(data,"level",4);
            if (!Set.of("硕士","博士").contains(level)) throw invalid("请选择培养层次");
        } else {
            level=db.query("SELECT h.degree_level FROM grad_m2_form_header h JOIN grad_m2_thesis_submission s USING(application_id,round_no) WHERE s.thesis_id=? AND h.degree_level IS NOT NULL ORDER BY h.filed_at DESC,s.round_no DESC LIMIT 1",
                (r,i)->r.getString(1),t.id()).stream().findFirst().orElse(null);
        }
        db.update("INSERT INTO grad_m2_form_header(application_id,round_no,form_kind,title_zh,degree_level,supplement_id) VALUES(?,?,?,?,?,?)",
            application,round,kind,title,level,null);
        int position=0;
        for (var attachmentPart : supplement) {
            String materialId=id();
            storeFile(t.id(),materialId,kind+"补充材料",user,DegreeFile.readMaterial(attachmentPart));
            db.update("INSERT INTO grad_m2_application_attachment(application_id,round_no,position_no,file_id) VALUES(?,?,?,?)",application,round,++position,materialId);
        }
        db.update("UPDATE grad_thesis_case SET case_title=?,attachment_id=? WHERE thesis_id=?",title,attachment,t.id());
    }
    public String create(Map<String,String> data,MultipartFile upload,List<MultipartFile> supplement) {
        var u=users.current();
        if (u.role()!=Role.STUDENT) throw ApiException.forbidden();
        String stage=switch(field(data,"level",4)) {
            case "博士" -> "博士预答辩"; case "硕士" -> "硕士导师审核"; default -> throw invalid("请选择培养层次");
        };
        String key=id(), fileId=id();
        var file=DegreeFile.read(upload);
        tx.executeWithoutResult(status -> {
            requireAdvisor(u.businessId(),data);
            db.update("INSERT INTO grad_thesis_case(thesis_id,case_title,student_id,stage,attachment_id,application_id) VALUES(?,?,?,?,?,?)",
                key,field(data,"title",500),u.businessId(),stage,fileId,id());
            checkMaterialSize(upload,supplement);
            storeFile(key,fileId,"论文草稿",u.userId(),file);
            try {
                db.update("INSERT INTO grad_m2_student_thesis(student_id,thesis_id) VALUES(?,?)",u.businessId(),key);
            } catch (org.springframework.dao.DuplicateKeyException duplicate) {
                throw new ApiException(HttpStatus.CONFLICT,"THESIS_EXISTS","已有毕业论文，请返回我的论文继续办理");
            }
            saveForm(find(key,false),"草稿审核",fileId,data,supplement,u.userId());
            db.update("UPDATE grad_m2_form_draft SET form_data=JSON_OBJECT() WHERE student_id=? AND scope_key='CREATE'",u.businessId());
            log(id(),key,"CREATE",stage,u,"提交论文草稿");
        });
        return key;
    }
    private void log(String event,String key,String code,String stage,CurrentUser u,String note) {
        db.update("INSERT INTO grad_m2_action(action_id,thesis_id,action_code,stage_after,operator_id,opinion) VALUES(?,?,?,?,?,?)",
            event,key,code,stage,u.userId(),note);
    }
    private String ref(String sql,String key) { return db.queryForObject(sql,String.class,key); }
    private int count(String sql,String key) { return db.queryForObject(sql,Integer.class,key); }
    private String defense(Thesis t) { return ref("SELECT MAX(defense_id) FROM grad_defense_record WHERE thesis_id=?",t.id()); }
    private String decision(Thesis t) { return ref("SELECT degree_decision_id FROM grad_m2_decision_case WHERE thesis_id=?",t.id()); }

    private boolean masterApproved(String key) {
        return count("SELECT COUNT(*) FROM grad_m2_action WHERE thesis_id=? AND action_code='MASTER_OK'",key)>0;
    }
    private String afterReview(Thesis t) {
        if (defense(t)!=null) return "答辩结论登记";
        return masterApproved(t.id()) ? "待上会" : "待申请答辩";
    }
    private void recordQualification(String key, Map<String,String> data, CurrentUser user) {
        if (!"已通过".equals(data.get("training")) || !"已通过".equals(data.get("credits")))
            throw invalid("培养完成情况和学分均须核验通过");
        db.update("INSERT INTO grad_m2_qualification(thesis_id,training_evidence,credit_evidence,checked_by) VALUES(?,?,?,?)",
            key,field(data,"trainingEvidence",500),field(data,"creditEvidence",500),user.userId());
    }
    private List<String> teachers(Map<String,String> data,String key) {
        var ids=new LinkedHashSet<String>();
        for (String raw:field(data,key,1000).split("[,，]",-1)) {
            String uid=accounts.query("SELECT user_id FROM scaffold_auth_account WHERE username=? AND role='TEACHER' AND enabled=TRUE",
                (r,n)->r.getString(1),raw.strip()).stream().findFirst().orElseThrow(()->invalid("未找到可用的教师账号"));
            if (!ids.add(uid)) throw invalid("教师名单有重复账号");
        }
        return List.copyOf(ids);
    }
    private void assign(Thesis t,Map<String,String> data) {
        var experts=teachers(data,"expert");
        int round=count("SELECT COALESCE(MAX(review_round),0)+1 FROM grad_thesis_review WHERE thesis_id=?",t.id());
        db.update("INSERT INTO grad_m2_expert_check(thesis_id,review_round,evidence,checked_by) VALUES(?,?,?,?)",t.id(),round,field(data,"expertEvidence",1000),users.current().userId());
        String[] groups=field(data,"expertGroup",5000).split("[,，]",-1);
        if (groups.length!=1 && groups.length!=experts.size()) throw invalid("组别须与专家一一对应，或统一填写一组");
        for (int i=0;i<experts.size();i++) {
            String group=groups[groups.length==1 ? 0 : i].strip();
            if(group.isEmpty() || group.length()>100) throw invalid("专家组别缺失或过长");
            db.update("INSERT INTO grad_thesis_review(review_id,thesis_id,expert_user_id,review_round,expert_group_code) VALUES(?,?,?,?,?)",id(),t.id(),experts.get(i),round,group);
        }
    }
    public void act(String key,DegreeStep step,Map<String,String> input,MultipartFile upload,List<MultipartFile> supplement) {
        tx.executeWithoutResult(status -> {
            var data=new HashMap<>(input);
            var u=users.current();
            var t=find(key,true);
            if (!visible(u,t) || step.role!=u.role()) throw ApiException.forbidden();
            if (!step.from.equals(t.stage())) throw new ApiException(HttpStatus.CONFLICT,"STALE_STAGE","记录已流转，请刷新");
            if (!allowed(u,t,step)) throw ApiException.forbidden();
            if (data.containsKey("version") && !String.valueOf(version(key)).equals(data.get("version")))
                throw new ApiException(HttpStatus.CONFLICT,"STALE_VERSION","记录已更新，请重新打开详情并核对后办理");
            if (Set.of(DegreeStep.SUBMIT,DegreeStep.RESUBMIT,DegreeStep.APPLY,DegreeStep.REVISION).contains(step)) requireAdvisor(t.student(),data);
            String purpose=switch(step) {
                case RESUBMIT -> "重新提交草稿"; case SUBMIT -> "正式送审稿"; case APPLY -> "正式答辩论文"; case REVISION -> "论文修改稿";
                case NOMINATE -> "上会评定材料"; case REVIEW -> "专家评阅结论"; case PHD_OK,PHD_BACK -> "预答辩结论";
                case DEFENSE,FAIL,DEFENSE_MODIFY -> "答辩纪要"; case GRANT,DENY -> "授予决定文件";
                default -> null;
            };
            if (!supplement.isEmpty() && step!=DegreeStep.RESUBMIT && step!=DegreeStep.APPLY && step!=DegreeStep.SUBMIT && step!=DegreeStep.REVISION)
                throw invalid("此事项无需补充材料");
            checkMaterialSize(upload,supplement);
            if (purpose!=null) {
                var file=DegreeFile.read(upload);
                if (step==DegreeStep.REVISION && db.queryForObject("SELECT COUNT(*) FROM grad_m2_submission_file WHERE thesis_id=? AND file_id=? AND sha256=?",Integer.class,key,t.attachment(),file.digest())>0)
                    throw invalid("修改稿与当前版本文件内容相同，请选择修改后的文件");
                String fileId=id();
                storeFile(key,fileId,purpose,u.userId(),file);
                data.put(purpose.equals("答辩纪要")?"minutes":"attachment",fileId);
            } else if (upload!=null) throw invalid("本操作无需提交附件");
            String note=field(data,"note",4000), event=id();
            String next=step.to;
            switch(step) {
                case MASTER_OK -> verifyLevel(data,"硕士");
                case PHD_PLAN -> {
                    verifyLevel(data,"博士");
                    String plan=id();
                    db.update("INSERT INTO grad_m2_predefense(predefense_id,application_id,thesis_id,round_no,conclusion,defense_at,predefense_venue) VALUES(?,?,?,?,?,?,?)",
                        plan,t.application(),key,count("SELECT COUNT(*)+1 FROM grad_m2_predefense WHERE thesis_id=?",key),"待举行",date(data,"date"),field(data,"venue",255));
                    for (String member:teachers(data,"panel")) db.update("INSERT INTO grad_m2_predefense_expert(predefense_id,predefense_expert_user_id) VALUES(?,?)",plan,member);
                }
                case PHD_OK,PHD_BACK -> db.update("UPDATE grad_m2_predefense SET conclusion=?,opinion=?,attachment_id=?,recorded_at=NOW() WHERE thesis_id=? AND conclusion='待举行'",step.label,note,data.get("attachment"),key);
                case RESUBMIT -> {
                    saveForm(t,"草稿审核",field(data,"attachment",50),data,supplement,u.userId());
                    String level=ref("SELECT h.degree_level FROM grad_m2_form_header h JOIN grad_m2_thesis_submission s USING(application_id,round_no) WHERE s.attachment_id=?",data.get("attachment"));
                    next=level==null ? ref("SELECT stage_after FROM grad_m2_action WHERE thesis_id=? AND action_code='CREATE'",key) : level.equals("博士") ? "博士预答辩" : "硕士导师审核";
                }
                case SUBMIT,APPLY -> saveForm(t,step==DegreeStep.SUBMIT?"正式送审":"正式答辩",field(data,"attachment",50),data,supplement,u.userId());
                case RECOMMEND,UNIT_RECOMMEND -> db.update("INSERT INTO grad_m2_recommendation(application_id,round_no,batch_code,recommended_by,opinion) SELECT application_id,round_no,?,?,? FROM grad_m2_thesis_submission WHERE thesis_id=? AND attachment_id=? AND application_id=?",
                    field(data,"batch",200),u.userId(),note,key,t.attachment(),t.application());
                case INTAKE,INTAKE_BACK -> {
                    db.update("INSERT INTO grad_m2_intake(intake_id,application_id,thesis_id,round_no,batch_code,decision,handled_at,handled_by) VALUES(?,?,?,?,?,?,NOW(),?)",
                        id(),t.application(),key,count("SELECT MAX(round_no) FROM grad_m2_thesis_submission WHERE application_id=?",t.application()),field(data,"batch",200),step.label,u.userId());
                    if (step==DegreeStep.INTAKE) assign(t,data);
                }
                case REVIEW -> {
                    String review=db.queryForObject("SELECT review_id FROM grad_thesis_review WHERE thesis_id=? AND expert_user_id=? AND result IS NULL",String.class,key,u.userId());
                    saveReviewItems(review,data);
                    db.update("UPDATE grad_thesis_review SET result=?,opinion=?,total_score=?,conclusion_attachment_id=?,reviewed_at=NOW() WHERE review_id=?",
                    field(data,"result",500),note,score(data,"score"),data.get("attachment"),review);
                    if (count("SELECT COUNT(*) FROM grad_thesis_review WHERE thesis_id=? AND result IS NULL",key)>0) next=step.from;
                }
                case SUMMARY,MODIFY,REASSIGN -> {
                    db.update("INSERT INTO grad_m2_review_summary(summary_id,approval_id,review_round,route,thesis_id) VALUES(?,?,?,?,?)",
                        id(),event,count("SELECT MAX(review_round) FROM grad_thesis_review WHERE thesis_id=?",key),step.label,key);
                    if (step==DegreeStep.REASSIGN) assign(t,data);
                    if (step==DegreeStep.SUMMARY) next=afterReview(t);
                }
                case REVISION -> {
                    String revision=id(),attachment=field(data,"attachment",50);
                    if (attachment.equals(t.attachment())) throw invalid("修改稿须选择新的附件版本，当前版本与原稿相同");
                    int round=count("SELECT COUNT(*)+1 FROM grad_m2_revision WHERE thesis_id=?",key);
                    db.update("INSERT INTO grad_m2_revision(revision_id,application_id,thesis_id,round_no,version_no,feedback,original_attachment_id,new_attachment_id) VALUES(?,?,?,?,?,?,?,?)",
                        revision,t.application(),key,round,"V"+round,note,t.attachment(),attachment);
                    if (!supplement.isEmpty()) {
                        if (supplement.size()!=1) throw invalid("请选择一份修改反馈说明");
                        String feedback=id();
                        storeFile(key,feedback,"修改反馈说明",u.userId(),DegreeFile.read(supplement.get(0)));
                        db.update("INSERT INTO grad_m2_revision_feedback_file(revision_id,file_id) VALUES(?,?)",revision,feedback);
                    }
                    int items=data.containsKey("itemCount") ? number(data,"itemCount",50) : 1;
                    if (items==0) throw invalid("请至少填写一条逐项回应");
                    for (int i=0;i<items;i++) saveResponse(revision,key,data,i,note);
                    db.update("UPDATE grad_thesis_case SET attachment_id=? WHERE thesis_id=?",attachment,key);
                }
                case VERIFY,REVISION_OK,REVISION_BACK,REREVIEW -> {
                    String column=step==DegreeStep.VERIFY ? "advisor_approval_id" : "verification_approval_id";
                    db.update("UPDATE grad_m2_revision SET "+column+"=? WHERE thesis_id=? ORDER BY round_no DESC LIMIT 1",event,key);
                    if (step==DegreeStep.REREVIEW) assign(t,data);
                    if (step==DegreeStep.REVISION_OK) next=afterReview(t);
                }
                case ARRANGE -> {
                    recordQualification(key,data,u);
                    db.update("INSERT INTO grad_defense_record(defense_id,application_id,thesis_id,venue,defense_at,modification_opinion,registered_by,registered_at) VALUES(?,?,?,?,?,'',?,NOW())",
                    id(),id(),key,field(data,"venue",255),date(data,"date"),u.userId());
                    var members=teachers(data,"committee");
                    var duties=field(data,"duties",2000).split("[,，]",-1);
                    if (duties.length!=members.size()) throw invalid("每位委员须有对应职务");
                    for (int i=0;i<members.size();i++) {
                        String duty=duties[i].strip();
                        if(duty.isEmpty() || duty.length()>100) throw invalid("委员职务缺失或过长");
                        db.update("INSERT INTO grad_m2_defense_committee(defense_id,committee_user_id,duty_code) VALUES(?,?,?)",defense(t),members.get(i),duty);
                    }
                }
                case DEFENSE,FAIL,DEFENSE_MODIFY -> db.update("UPDATE grad_defense_record SET result=?,modification_opinion=?,minutes_attachment_id=?,assessment_score=?,registered_by=?,registered_at=NOW() WHERE thesis_id=?",step.label,note,field(data,"minutes",50),score(data,"score"),u.userId(),key);
                case NOMINATE -> {
                    String batch=field(data,"batch",200), cat=field(data,"category",100);
                    String defenseId=defense(t);
                    if (defenseId==null) {
                        if (!masterApproved(key)) throw invalid("该记录缺少已核实的硕士层次或正式答辩依据");
                        recordQualification(key,data,u);
                        String candidate=id();
                        db.update("INSERT INTO grad_m2_degree_candidate(candidate_id,application_id,round_no,student_id,assessment_batch_code,degree_category_code,material_attachment_id,college_approval_id,candidate_review_result) VALUES(?,?,1,?,?,?,?,?,?)",
                            candidate,id(),t.student(),batch,cat,data.get("attachment"),event,"审核通过");
                        db.update("INSERT INTO grad_m2_master_assessment(candidate_id,thesis_id) VALUES(?,?)",candidate,key);
                        break;
                    }
                    // 旧版暂缓记录可能已经占用同一候选键，保留原表决引用。
                    db.update("INSERT INTO grad_m2_degree_candidate(candidate_id,application_id,round_no,student_id,defense_id,assessment_batch_code,degree_category_code,material_attachment_id,college_approval_id,candidate_review_result) VALUES(?,?,1,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE candidate_id=candidate_id",
                        id(),id(),t.student(),defenseId,batch,cat,data.get("attachment"),event,"审核通过");
                    int matched=db.update("UPDATE grad_m2_degree_candidate SET degree_category_code=?,material_attachment_id=?,college_approval_id=?,candidate_review_result='审核通过' WHERE defense_id=? AND student_id=? AND assessment_batch_code=? AND (degree_category_code IS NULL OR degree_category_code=?)",cat,data.get("attachment"),event,defenseId,t.student(),batch,cat);
                    if (matched!=1) throw invalid("候选记录与原评定批次或学位类别不符");
                }
                case VOTE -> {
                    String verdict=field(data,"result",50);
                    next=switch(verdict) {
                        case "同意授予" -> "授予登记"; case "暂缓" -> "待上会"; case "不同意授予" -> "不授予";
                        default -> throw invalid("请选择会议决定");
                    };
                    vote(t,data);
                }
                case GRANT,DENY -> { ensureCategory(t,data);
                    db.update("INSERT INTO grad_degree_decision(degree_decision_id,defense_id,vote_id,student_id,decision,document_attachment_id,decided_at,registered_at,registered_by) VALUES(?,?,?,?,?,?,?,NOW(),?)",
                    id(),defense(t),ref("SELECT v.vote_id FROM grad_m2_meeting_vote v JOIN grad_m2_candidate_case c ON c.candidate_id=v.candidate_id WHERE c.thesis_id=? AND v.decision='同意授予'",t.id()),t.student(),step.label,field(data,"attachment",50),date(data,"date"),u.userId());
                    if(step==DegreeStep.GRANT) ensureAwardDate(t,data);
                }
                case CATEGORY -> { ensureCategory(t,data); ensureAwardDate(t,data); }
                case REPORT,SAVE_REPORT -> report(t,data,step==DegreeStep.REPORT);
                case RETURN_REPORT,CONFIRM -> {
                    if (step==DegreeStep.CONFIRM) { ensureCategory(t,data); ensureAwardDate(t,data); }
                    db.update("UPDATE grad_m2_reporting_submission SET confirmation_approval_id=? WHERE report_id=(SELECT report_id FROM grad_m2_reporting WHERE degree_decision_id=?) ORDER BY round_no DESC LIMIT 1",event,decision(t));
                }
                default -> { /* 其余审核的结论、意见、人员和时间由办理轨迹保存。 */ }
            }
            db.update("UPDATE grad_thesis_case SET stage=? WHERE thesis_id=?",next,key);
            if (step==DegreeStep.APPLY || step==DegreeStep.SUBMIT || step==DegreeStep.RESUBMIT)
                db.update("UPDATE grad_m2_form_draft SET form_data=JSON_OBJECT() WHERE student_id=? AND scope_key=?",u.businessId(),key+":"+step.name()+":"+version(key));
            log(event,key,step.name(),next,u,note);
        });
    }
    private void saveResponse(String revision,String thesis,Map<String,String> data,int index,String note) {
        String suffix=index==0 ? "" : Integer.toString(index);
        String source=field(data,"sourceId"+suffix,50);
        boolean defense=db.queryForObject("SELECT COUNT(*) FROM grad_defense_record WHERE thesis_id=? AND defense_id=? AND result IS NOT NULL",Integer.class,thesis,source)>0;
        boolean item=db.queryForObject("SELECT COUNT(*) FROM grad_m2_review_item i JOIN grad_thesis_review r USING(review_id) WHERE r.thesis_id=? AND i.item_id=?",Integer.class,thesis,source)>0;
        if (!defense && !item && db.queryForObject("SELECT COUNT(*) FROM grad_thesis_review WHERE thesis_id=? AND review_id=? AND result IS NOT NULL",Integer.class,thesis,source)==0)
            throw invalid("原意见须属于当前论文且已登记");
        String response=index==0 && !data.containsKey("response") ? note : field(data,"response"+suffix,4000);
        db.update("INSERT INTO grad_m2_revision_response(response_id,revision_id,review_id,item_id,defense_id,change_location,response_text,source_opinion_locator) VALUES(?,?,?,?,?,?,?,?)",
            id(),revision,defense||item?null:source,item?source:null,defense?source:null,field(data,"location"+suffix,500),response,field(data,"locator"+suffix,500));
    }
    private void saveReviewItems(String review,Map<String,String> data) {
        int size=number(data,"reviewItemCount",50);
        if (size<1) throw invalid("请填写至少一项评阅意见");
        for (int i=0;i<size;i++) {
            try {
                db.update("INSERT INTO grad_m2_review_item(item_id,review_id,item_code,score,opinion) VALUES(?,?,?,?,?)",
                    id(),review,field(data,"itemCode"+i,100),score(data,"itemScore"+i),field(data,"itemOpinion"+i,4000));
            } catch (org.springframework.dao.DuplicateKeyException duplicate) { throw invalid("本轮评阅项目不能重复"); }
        }
    }
    private String category(Thesis t) {
        return db.queryForObject("SELECT c.degree_category_code FROM grad_m2_candidate_case c JOIN grad_m2_meeting_vote v USING(candidate_id) WHERE c.thesis_id=? AND v.decision='同意授予'",String.class,t.id());
    }
    private void ensureCategory(Thesis t,Map<String,String> data) {
        if (category(t)==null) {
            db.update("UPDATE grad_m2_degree_candidate c JOIN grad_m2_candidate_case k USING(candidate_id) JOIN grad_m2_meeting_vote v ON v.candidate_id=c.candidate_id SET c.degree_category_code=? WHERE k.thesis_id=? AND v.decision='同意授予'",
                field(data,"category",100),t.id());
        }
    }
    private void vote(Thesis t,Map<String,String> data) {
        int present=number(data,"present",100000), yes=number(data,"yes",100000),no=number(data,"no",100000), abstain=number(data,"abstain",100000);
        int expected=number(data,"expected",100000);
        if (expected<present) throw invalid("实到人数不能超过应到人数");
        if (present==0 || present!=yes+no+abstain) throw invalid("同意、反对与弃权票数之和须等于实到人数");
        String batch=field(data,"batch",200), session=field(data,"session",200);
        if (!batch.equals(t.evaluationBatch())) throw invalid("须选择该生已审核的上会批次");
        String candidate=db.queryForObject("SELECT candidate_id FROM grad_m2_candidate_case WHERE thesis_id=? AND assessment_batch_code=? AND material_attachment_id IS NOT NULL",String.class,t.id(),batch);
        var at=date(data,"date");
        String proposed=id();
        db.update("INSERT INTO grad_m2_meeting_batch(batch_code,session_no,meeting_id) VALUES(?,?,?) ON DUPLICATE KEY UPDATE meeting_id=meeting_id",batch,session,proposed);
        String meeting=db.queryForObject("SELECT meeting_id FROM grad_m2_meeting_batch WHERE batch_code=? AND session_no=? FOR UPDATE",String.class,batch,session);
        if (meeting.equals(proposed)) {
            db.update("INSERT INTO grad_m2_meeting(meeting_id,meeting_at,expected_count,actual_count,meeting_session_no) VALUES(?,?,?,?,?)",meeting,at,expected,present,session);
        } else if (db.queryForObject("SELECT COUNT(*) FROM grad_m2_meeting WHERE meeting_id=? AND meeting_at=? AND expected_count=? AND actual_count=?",Integer.class,meeting,at,expected,present)!=1) {
            throw invalid("同批次同届会议的时间和人数须与首次登记一致");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM grad_m2_meeting_vote WHERE meeting_id=? AND candidate_id=?",Integer.class,meeting,candidate)>0)
            throw invalid("本场会议已登记该生表决，再次审议请选择新届次");
        db.update("INSERT INTO grad_m2_meeting_vote(vote_id,candidate_id,meeting_id,agree_count,against_count,abstain_count,decision) VALUES(?,?,?,?,?,?,?)",
            id(),candidate,meeting,yes,no,abstain,field(data,"result",50));
    }
    private static void verifyLevel(Map<String,String> data,String level) {
        if (!level.equals(data.get("verifiedLevel"))) throw invalid("学籍层次须核对一致后才能通过");
    }
    private String awardDate(Thesis t) {
        return db.query("SELECT award_date FROM grad_m2_award_date WHERE degree_decision_id=?",(r,i)->r.getString(1),decision(t)).stream().findFirst().orElse(null);
    }
    private void ensureAwardDate(Thesis t,Map<String,String> data) {
        if (awardDate(t)!=null) return;
        try {
            var date=java.time.LocalDate.parse(field(data,"awardDate",10));
            db.update("INSERT INTO grad_m2_award_date(degree_decision_id,award_date) VALUES(?,?)",decision(t),date);
        } catch (DateTimeParseException e) { throw invalid("授予日期无效"); }
    }
    private void report(Thesis t,Map<String,String> data,boolean submit) {
        String category=category(t),award=awardDate(t);
        if (!submit) {
            data.putIfAbsent("reportStudent",t.student());
            data.putIfAbsent("reportCategory",category);
            data.putIfAbsent("reportDate",award);
        }
        if(submit && (category==null || award==null)) throw invalid("请管理员补齐历史授予资料后提交");
        if(submit && (!t.student().equals(data.get("reportStudent")) || !category.equals(data.get("reportCategory")) || !award.equals(data.get("reportDate"))))
            throw invalid("报盘学号、学位类别或授予日期与授予记录不一致");
        String decision=decision(t),value=field(data,"payload",4000);
        db.update("INSERT INTO grad_m2_reporting(report_id,degree_decision_id,application_id,payload,saved_at) VALUES(?,?,?,JSON_OBJECT('申报内容',?,'学号',?,'学位类别',?,'授予日期',?),NOW()) ON DUPLICATE KEY UPDATE payload=VALUES(payload),saved_at=NOW()",
            id(),decision,id(),value,data.get("reportStudent"),data.get("reportCategory"),data.get("reportDate"));
        if (!submit) return;
        String report=ref("SELECT report_id FROM grad_m2_reporting WHERE degree_decision_id=?",decision);
        db.update("INSERT INTO grad_m2_reporting_submission(report_id,round_no,submitted_at,submitted_snapshot) SELECT report_id,?,NOW(),payload FROM grad_m2_reporting WHERE report_id=?",
            count("SELECT COUNT(*)+1 FROM grad_m2_reporting_submission WHERE report_id=?",report),report);
    }
}
