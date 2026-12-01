package com.group13.postgraduate.modules.m3.repository;

import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.modules.m3.model.dto.M3Requests.*;
import com.group13.postgraduate.modules.m3.model.entity.M3Models.*;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.function.Supplier;

import javax.sql.DataSource;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcM3Repository implements M3Repository {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public JdbcM3Repository(
            @Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource source) {
        this.jdbc = jdbc;
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
    }

    private String id() {
        return UUID.randomUUID().toString();
    }

    private <T> List<T> query(Class<T> type, String sql, Object... args) {
        return jdbc.query(sql, new DataClassRowMapper<>(type), args);
    }

    private <T> T one(Class<T> type, String table, String id, boolean lock) {
        // table is a literal supplied only by the typed methods below, never HTTP input.
        return query(
                        type,
                        "SELECT * FROM " + table + " WHERE id=?" + (lock ? " FOR UPDATE" : ""),
                        id)
                .stream()
                .findFirst()
                .orElseThrow(ApiException::notFound);
    }

    public <T> T transaction(Supplier<T> action) {
        return tx.execute(s -> action.get());
    }

    public List<Application> applications() {
        return query(Application.class, "SELECT * FROM m3_application ORDER BY updated_at DESC,id");
    }

    public Application application(String id, boolean lock) {
        return one(Application.class, "m3_application", id, lock);
    }

    public String createApplication(Student s, ApplicationInput i) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_application"
                    + " (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement)"
                    + " VALUES (?,?,?,?,?,?,?,?,?)",
                id,
                s.studentId(),
                s.unitId(),
                s.batchId(),
                i.category(),
                i.project(),
                i.period().strip(),
                i.ruleRef().strip(),
                i.statement().strip());
        return id;
    }

    public void updateApplication(String id, ApplicationInput i) {
        jdbc.update(
                "UPDATE m3_application SET"
                    + " category=?,project=?,period=?,rule_ref=?,statement=?,updated_at=CURRENT_TIMESTAMP"
                    + " WHERE id=?",
                i.category(),
                i.project(),
                i.period().strip(),
                i.ruleRef().strip(),
                i.statement().strip(),
                id);
    }

    public void deleteDraft(String id) {
        jdbc.update("DELETE FROM m3_material WHERE application_id=?", id);
        jdbc.update("DELETE FROM m3_application WHERE id=?", id);
    }

    public void transition(String id, String status, String result) {
        jdbc.update(
                "UPDATE m3_application SET status=?,result_ref=?,updated_at=CURRENT_TIMESTAMP WHERE"
                    + " id=?",
                status,
                result,
                id);
    }

    public String review(
            String app,
            String actor,
            String role,
            String action,
            String opinion,
            String evidence,
            String snapshot) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_review"
                    + " (id,application_id,actor_id,actor_role,action,opinion,evidence_ref,snapshot_json)"
                    + " VALUES (?,?,?,?,?,?,?,?)",
                id,
                app,
                actor,
                role,
                action,
                opinion.strip(),
                evidence.strip(),
                snapshot);
        return id;
    }

    public List<Review> reviews(String id) {
        return query(
                Review.class,
                "SELECT * FROM m3_review WHERE application_id=? ORDER BY sequence_no",
                id);
    }

    public List<Material> materials(String id) {
        return query(
                Material.class,
                "SELECT id,application_id,file_name,media_type,file_size FROM m3_material WHERE"
                    + " application_id=? AND active=TRUE ORDER BY created_at,id",
                id);
    }

    public List<Material> materialHistory(String id) {
        return query(
                Material.class,
                "SELECT id,application_id,file_name,media_type,file_size FROM m3_material WHERE"
                    + " application_id=? ORDER BY created_at,id",
                id);
    }

    public void material(Material m, byte[] bytes) {
        jdbc.update(
                "INSERT INTO m3_material"
                    + " (id,application_id,file_name,media_type,file_size,file_content) VALUES"
                    + " (?,?,?,?,?,?)",
                m.id(),
                m.applicationId(),
                m.fileName(),
                m.mediaType(),
                m.fileSize(),
                bytes);
    }

    public void removeMaterial(String id, String material) {
        if (jdbc.update(
                        "UPDATE m3_material SET active=FALSE WHERE application_id=? AND id=? AND"
                            + " active=TRUE",
                        id,
                        material)
                != 1) throw ApiException.notFound();
    }

    public byte[] file(String id, String material) {
        return jdbc
                .query(
                        "SELECT file_content FROM m3_material WHERE application_id=? AND id=?",
                        (r, n) -> r.getBytes(1),
                        id,
                        material)
                .stream()
                .findFirst()
                .orElseThrow(ApiException::notFound);
    }

    public List<Publicity> publicities(String id) {
        return query(
                Publicity.class,
                "SELECT p.* FROM m3_publicity p JOIN m3_publicity_member m ON p.id=m.publicity_id"
                    + " WHERE m.application_id=? ORDER BY p.created_at,p.id",
                id);
    }

    public Publicity publicity(String id, boolean lock) {
        return one(Publicity.class, "m3_publicity", id, lock);
    }

    public List<String> publicityMembers(String id) {
        return jdbc.query(
                "SELECT application_id FROM m3_publicity_member WHERE publicity_id=? ORDER BY"
                    + " application_id",
                (r, n) -> r.getString(1),
                id);
    }

    public String createPublicity(
            PublicityInput i, String stage, String period, String actor, String calendar) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_publicity"
                    + " (id,period,stage,starts_on,ends_on,required_days,calendar_ref,notice_ref,calendar_json,actor_id)"
                    + " VALUES (?,?,?,?,?,?,?,?,?,?)",
                id,
                period,
                stage,
                i.startsOn(),
                i.endsOn(),
                i.requiredDays(),
                i.calendarRef().strip(),
                i.noticeRef().strip(),
                calendar,
                actor);
        return id;
    }

    public void publicityMember(String p, String id, String review) {
        jdbc.update(
                "INSERT INTO m3_publicity_member (publicity_id,application_id,review_id) VALUES"
                    + " (?,?,?)",
                p,
                id,
                review);
    }

    public void closePublicity(String id, String evidence) {
        jdbc.update("UPDATE m3_publicity SET closed=TRUE,closure_ref=? WHERE id=?", evidence, id);
    }

    public String handover(HandoverInput i, String actor) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_handover (id,resource_type,recipient,channel,evidence_ref,actor_id)"
                    + " VALUES (?,?,?,?,?,?)",
                id,
                i.resourceType(),
                i.recipient().strip(),
                i.channel().strip(),
                i.evidenceRef().strip(),
                actor);
        return id;
    }

    public void handoverMember(
            String handover, String id, String basis, java.math.BigDecimal amount) {
        jdbc.update(
                "INSERT INTO m3_handover_member (handover_id,resource_id,basis_ref,amount) VALUES"
                    + " (?,?,?,?)",
                handover,
                id,
                basis,
                amount);
    }

    public List<Handover> handovers(String id) {
        return query(
                Handover.class,
                "SELECT h.* FROM m3_handover h JOIN m3_handover_member m ON h.id=m.handover_id"
                    + " WHERE m.resource_id=? ORDER BY h.created_at,h.id",
                id);
    }

    public List<Grant> grants() {
        return query(Grant.class, "SELECT * FROM m3_grant ORDER BY updated_at DESC,id");
    }

    public Grant grant(String id, boolean lock) {
        return one(Grant.class, "m3_grant", id, lock);
    }

    public String createGrant(Student s, GrantInput i) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_grant"
                    + " (id,student_id,unit_id,batch_id,period,starts_on,ends_on,amount,eligibility,evidence_ref,reason)"
                    + " VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                id,
                s.studentId(),
                s.unitId(),
                s.batchId(),
                i.period().strip(),
                i.startsOn(),
                i.endsOn(),
                i.amount(),
                i.eligibility(),
                i.evidenceRef().strip(),
                i.reason().strip());
        return id;
    }

    public void updateGrant(String id, GrantInput i) {
        jdbc.update(
                "UPDATE m3_grant SET"
                    + " starts_on=?,ends_on=?,amount=?,eligibility=?,evidence_ref=?,reason=?,status='DRAFT',revision=revision+1,updated_at=CURRENT_TIMESTAMP"
                    + " WHERE id=?",
                i.startsOn(),
                i.endsOn(),
                i.amount(),
                i.eligibility(),
                i.evidenceRef().strip(),
                i.reason().strip(),
                id);
    }

    public void grantStatus(String id, String status) {
        jdbc.update(
                "UPDATE m3_grant SET status=?,updated_at=CURRENT_TIMESTAMP WHERE id=?", status, id);
    }

    public void grantChange(String id, int revision, String json, String actor) {
        jdbc.update(
                "INSERT INTO m3_grant_change (grant_id,revision,snapshot_json,actor_id) VALUES"
                    + " (?,?,?,?)",
                id,
                revision,
                json,
                actor);
    }

    public List<Map<String, Object>> grantHistory(String id) {
        return jdbc.query(
                "SELECT revision,snapshot_json,actor_id,created_at FROM m3_grant_change WHERE"
                    + " grant_id=? ORDER BY revision",
                (r, n) ->
                        Map.<String, Object>of(
                                "revision",
                                r.getInt(1),
                                "snapshot",
                                r.getString(2),
                                "actorId",
                                r.getString(3),
                                "createdAt",
                                r.getTimestamp(4).toLocalDateTime()),
                id);
    }

    public List<Job> jobs() {
        return query(Job.class, "SELECT * FROM m3_job ORDER BY starts_on DESC,id");
    }

    public Job job(String id, boolean lock) {
        return one(Job.class, "m3_job", id, lock);
    }

    public String createJob(JobInput i, String owner) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_job"
                    + " (id,kind,title,owner_id,unit_id,batch_id,starts_on,ends_on,capacity,requirements,source_ref)"
                    + " VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                id,
                i.kind(),
                i.title().strip(),
                owner,
                i.unitId().strip(),
                i.batchId().strip(),
                i.startsOn(),
                i.endsOn(),
                i.capacity(),
                i.requirements().strip(),
                i.sourceRef().strip());
        return id;
    }

    public void jobState(String id, boolean open) {
        jdbc.update("UPDATE m3_job SET open=? WHERE id=?", open, id);
    }

    public void jobTeacher(String id, String teacherId) {
        jdbc.update("UPDATE m3_job SET owner_id=? WHERE id=?", teacherId, id);
    }

    public List<Appointment> appointments() {
        return query(Appointment.class, "SELECT * FROM m3_appointment ORDER BY created_at DESC,id");
    }

    public Appointment appointment(String id, boolean lock) {
        return one(Appointment.class, "m3_appointment", id, lock);
    }

    public List<Appointment> jobAppointments(String jobId) {
        // 调用方先锁岗位；锁定读取当前状态，避免 MySQL 一致性快照中的旧审批结果。
        return query(
                Appointment.class,
                "SELECT * FROM m3_appointment WHERE job_id=? ORDER BY id FOR UPDATE",
                jobId);
    }

    public String apply(Job j, Student s, String statement) {
        String id = id();
        int attempt =
                jdbc.queryForObject(
                        "SELECT COALESCE(MAX(attempt_no),0)+1 FROM m3_appointment WHERE job_id=?"
                                + " AND student_id=?",
                        Integer.class,
                        j.id(),
                        s.studentId());
        jdbc.update(
                "INSERT INTO m3_appointment"
                    + " (id,job_id,student_id,unit_id,batch_id,attempt_no,statement) VALUES"
                    + " (?,?,?,?,?,?,?)",
                id,
                j.id(),
                s.studentId(),
                s.unitId(),
                s.batchId(),
                attempt,
                statement.strip());
        return id;
    }

    public void withdrawAppointment(String id) {
        jdbc.update("UPDATE m3_appointment SET status='WITHDRAWN' WHERE id=?", id);
    }

    public void appointmentDecision(String id, String status, Decision i, String actor) {
        jdbc.update(
                "UPDATE m3_appointment SET"
                        + " status=?,decision_opinion=?,decision_ref=?,decision_actor=? WHERE id=?",
                status,
                i.opinion().strip(),
                i.evidenceRef().strip(),
                actor,
                id);
    }

    public List<Assessment> assessments(String id) {
        return query(
                Assessment.class,
                "SELECT * FROM m3_assessment WHERE appointment_id=? ORDER BY starts_on,id",
                id);
    }

    public Assessment assessment(String id) {
        return one(Assessment.class, "m3_assessment", id, false);
    }

    public String assess(String id, AssessmentInput i, String actor) {
        String aid = id();
        jdbc.update(
                "INSERT INTO m3_assessment"
                    + " (id,appointment_id,period,starts_on,ends_on,passed,opinion,evidence_ref,actor_id)"
                    + " VALUES (?,?,?,?,?,?,?,?,?)",
                aid,
                id,
                i.period().strip(),
                i.startsOn(),
                i.endsOn(),
                i.passed(),
                i.opinion().strip(),
                i.evidenceRef().strip(),
                actor);
        return aid;
    }

    public List<Allowance> allowances(String id) {
        return query(
                Allowance.class,
                "SELECT a.* FROM m3_allowance a JOIN m3_assessment s ON a.assessment_id=s.id WHERE"
                    + " s.appointment_id=? ORDER BY a.created_at,a.id",
                id);
    }

    public Allowance allowance(String id, boolean lock) {
        return one(Allowance.class, "m3_allowance", id, lock);
    }

    public String allowance(String assessment, AllowanceInput i, String actor) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_allowance (id,assessment_id,amount,evidence_ref,actor_id) VALUES"
                    + " (?,?,?,?,?)",
                id,
                assessment,
                i.amount(),
                i.evidenceRef().strip(),
                actor);
        return id;
    }

    public void allowanceStatus(String id, String status) {
        jdbc.update("UPDATE m3_allowance SET status=? WHERE id=?", status, id);
    }

    public List<Program> programs() {
        return query(Program.class, "SELECT * FROM m3_other_program ORDER BY period DESC,id");
    }

    public Program program(String id) {
        return one(Program.class, "m3_other_program", id, false);
    }

    public String program(ProgramInput i) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_other_program"
                    + " (id,title,unit_id,batch_id,period,requirements,missing_rules,source_ref)"
                    + " VALUES (?,?,?,?,?,?,?,?)",
                id,
                i.title().strip(),
                i.unitId().strip(),
                i.batchId().strip(),
                i.period().strip(),
                i.requirements().strip(),
                i.missingRules().strip(),
                i.sourceRef().strip());
        return id;
    }

    public List<OtherResult> otherResults() {
        return query(OtherResult.class, "SELECT * FROM m3_other_result ORDER BY id");
    }

    public String otherResult(String program, OtherResultInput i, boolean testData) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_other_result (id,program_id,student_id,result,source_ref,test_data)"
                    + " VALUES (?,?,?,?,?,?)",
                id,
                program,
                i.studentId(),
                i.result().strip(),
                i.sourceRef().strip(),
                testData);
        return id;
    }

    public List<Payment> payments(String type, String id) {
        return query(
                Payment.class,
                "SELECT * FROM m3_payment_reference WHERE resource_type=? AND resource_id=? ORDER"
                    + " BY paid_on,id",
                type,
                id);
    }

    public String payment(PaymentInput i, String actor, String basis, boolean testData) {
        String id = id();
        jdbc.update(
                "INSERT INTO m3_payment_reference"
                    + " (id,resource_type,resource_id,basis_ref,receipt_ref,amount,paid_on,source_ref,actor_id,test_data)"
                    + " VALUES (?,?,?,?,?,?,?,?,?,?)",
                id,
                i.resourceType(),
                i.resourceId(),
                basis,
                i.receiptRef().strip(),
                i.amount(),
                i.paidOn(),
                i.sourceRef().strip(),
                actor,
                testData);
        return id;
    }
}
