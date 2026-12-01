package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;

import com.group13.postgraduate.modules.m4.model.dto.M4DoctoralRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class M4DoctoralService {
    private static final String APPLICATIONS = """
            SELECT a.*, c.major_name, c.degree_type, t.plan_group,
                (SELECT MAX(material_batch_version) FROM doctoral_application_material d WHERE d.application_id = a.application_id) AS material_version,
                r.review_id, r.material_review_result, r.shortlist_status, r.review_score
            FROM doctoral_application a JOIN admission_catalog_entry c ON c.catalog_entry_id = a.catalog_entry_id
            JOIN m4_doctoral_track t ON t.application_id = a.application_id
            LEFT JOIN doctoral_material_review r ON r.application_id = a.application_id
              AND r.review_version = (SELECT MAX(v.review_version) FROM doctoral_material_review v WHERE v.application_id = a.application_id)
            WHERE c.training_unit_code = ? AND a.batch_code = ? AND a.source_system = 'COURSE_MOCK'
            """;
    private final M4WorkflowStore db;
    private final M4RulesService rules;

    public M4DoctoralService(M4WorkflowStore db, M4RulesService rules) {
        this.db = db;
        this.rules = rules;
    }

    public List<Map<String,Object>> applications(Scope scope) {
        return db.rows(APPLICATIONS + " ORDER BY a.application_id", scope.unitId(), scope.batchId());
    }

    private Map<String,Object> application(Scope scope, long id) {
        return db.required(APPLICATIONS + " AND a.application_id = ?", scope.unitId(), scope.batchId(), id);
    }

    public record Details(Map<String,Object> application, List<Map<String,Object>> materials,
            List<Map<String,Object>> reviews, List<Map<String,Object>> assessments, List<Map<String,Object>> components) {}

    public Details details(Scope scope, long id) {
        return new Details(application(scope, id), db.rows("""
                SELECT * FROM doctoral_application_material WHERE application_id = ? ORDER BY material_batch_version DESC, material_code
                """, id), db.rows("""
                SELECT * FROM doctoral_material_review WHERE application_id = ? ORDER BY review_version DESC
                """, id), db.rows("""
                SELECT a.*, r.review_version FROM doctoral_assessment a JOIN doctoral_material_review r ON r.review_id = a.review_id
                WHERE r.application_id = ? ORDER BY r.review_version DESC, a.assessment_version DESC
                """, id), db.rows("""
                SELECT c.* FROM doctoral_assessment_component c JOIN doctoral_assessment a ON a.assessment_id = c.assessment_id
                JOIN doctoral_material_review r ON r.review_id = a.review_id WHERE r.application_id = ?
                ORDER BY c.assessment_id DESC, c.component_code
                """, id));
    }

    public long receive(Scope scope, Application input) {
        requiredText(input.sourceApplicationNo(), 64, "博士申请来源编号");
        requiredText(input.candidateId(), 32, "来源考生标识");
        requiredText(input.planGroup(), 64, "博士实际计划分组");
        var normalizedTutor = input.tutorId() == null || input.tutorId().isBlank() ? null : requiredText(input.tutorId(), 32, "报考导师");
        var codes = new HashSet<String>();
        for (var m : input.materials()) {
            if (!codes.add(requiredText(m.code(), 32, "材料编号"))) throw invalid("一个批次不能重复填写材料编号");
            requiredText(m.type(), 32, "材料类别");
            requiredText(m.ref(), 255, "材料引用");
        }
        return db.change(scope, () -> {
            var catalog = rules.catalog(scope, input.catalogEntryId());
            if (!"DOCTOR".equals(catalog.get("education_level"))) throw invalid("博士申请须对应博士目录");
            var reference = rules.publishedReference(scope, input.catalogEntryId());
            if ("ACADEMIC".equals(catalog.get("degree_type")) && normalizedTutor == null) {
                throw invalid("学术学位博士申请须填写报考导师");
            }
            if (normalizedTutor != null && db.one("""
                    SELECT t.qualification_id FROM annual_reference_tutor rt JOIN tutor_qualification t
                      ON t.qualification_id = rt.qualification_id
                    JOIN m4_qualification_scope s ON s.qualification_id = t.qualification_id
                    WHERE rt.reference_id = ? AND t.tutor_id = ? AND t.qualification_status = 'VALID'
                      AND s.batch_code = ? AND NOT EXISTS (SELECT 1 FROM m4_qualification_scope n
                        WHERE n.batch_code = s.batch_code AND n.source_qualification_no = s.source_qualification_no
                          AND n.revision_no > s.revision_no)
                    """, id(reference, "reference_id"), normalizedTutor, scope.batchId()).isEmpty()) {
                throw conflict("报考导师缺少该目录发布中的有效资格");
            }
            int year = number(catalog, "admission_year");
            var old = db.one("""
                    SELECT a.*, t.plan_group, c.training_unit_code FROM doctoral_application a
                    JOIN m4_doctoral_track t ON t.application_id = a.application_id
                    JOIN admission_catalog_entry c ON c.catalog_entry_id = a.catalog_entry_id
                    WHERE a.source_system = 'COURSE_MOCK' AND a.source_application_no = ? AND a.admission_year = ?
                    FOR UPDATE
                    """, input.sourceApplicationNo(), year);
            long applicationId;
            if (old.isEmpty()) {
                if (input.materialVersion() != 1) throw invalid("首次接收的博士材料版本须为 1");
                applicationId = db.insert("""
                        INSERT INTO doctoral_application (admission_year, source_system, source_application_no, candidate_id,
                            batch_code, catalog_entry_id, tutor_id, submitted_at)
                        VALUES (?, 'COURSE_MOCK', ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """, year, input.sourceApplicationNo(), input.candidateId(), scope.batchId(), input.catalogEntryId(), normalizedTutor);
                db.update("INSERT INTO m4_doctoral_track (application_id, plan_group) VALUES (?, ?)",
                        applicationId, input.planGroup());
            } else {
                var item = old.get();
                if (!scope.unitId().equals(item.get("training_unit_code")) || !scope.batchId().equals(item.get("batch_code"))
                        || !input.candidateId().equals(item.get("candidate_id"))
                        || input.catalogEntryId() != id(item, "catalog_entry_id")
                        || !input.planGroup().equals(item.get("plan_group"))
                        || !Objects.equals(normalizedTutor, item.get("tutor_id"))) {
                    throw conflict("该来源申请的考生、范围、导师或计划组与已有记录不符");
                }
                applicationId = id(item, "application_id");
                var details = application(scope, applicationId);
                var current = number(details, "material_version");
                if (input.materialVersion() == current && sameMaterials(applicationId, input)) return applicationId;
                if (input.materialVersion() != current + 1) throw conflict("补交材料须接续当前批次版本");
            }
            for (var m : input.materials()) {
                db.update("""
                        INSERT INTO doctoral_application_material (application_id, material_batch_version,
                            material_code, material_type, material_ref, submitted_at) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """, applicationId, input.materialVersion(), m.code(), m.type(), m.ref());
            }
            return applicationId;
        });
    }

    private boolean sameMaterials(long applicationId, Application input) {
        var old = db.rows("""
                SELECT material_code, material_type, material_ref FROM doctoral_application_material
                WHERE application_id = ? AND material_batch_version = ?
                """, applicationId, input.materialVersion());
        return old.size() == input.materials().size() && input.materials().stream().allMatch(m ->
                old.stream().anyMatch(row -> m.code().equals(row.get("material_code"))
                    && m.type().equals(row.get("material_type")) && m.ref().equals(row.get("material_ref"))));
    }

    public List<Map<String,Object>> conditions(Scope scope, long catalogId) {
        rules.catalog(scope, catalogId);
        return db.rows("SELECT * FROM doctoral_screening_rule WHERE catalog_entry_id = ? AND batch_code = ? ORDER BY version_no DESC",
                catalogId, scope.batchId());
    }

    public long createCondition(Scope scope, Screening input) {
        requiredText(input.sourceRef(), 255, "入围条件依据");
        return db.change(scope, () -> {
            if (!"DOCTOR".equals(rules.catalog(scope, input.catalogEntryId()).get("education_level"))) {
                throw invalid("入围条件须对应博士目录");
            }
            int next = number(db.required("""
                    SELECT COALESCE(MAX(version_no),0)+1 AS next_no FROM doctoral_screening_rule
                    WHERE catalog_entry_id = ? AND batch_code = ?
                    """, input.catalogEntryId(), scope.batchId()), "next_no");
            return db.insert("""
                    INSERT INTO doctoral_screening_rule (catalog_entry_id, batch_code, version_no, minimum_review_score,
                        max_shortlist_count, additional_conditions, condition_status, source_ref)
                    VALUES (?, ?, ?, ?, ?, ?, 'DRAFT', ?)
                    """, input.catalogEntryId(), scope.batchId(), next, input.minimum(), input.maxShortlist(), input.extra(),
                    input.sourceRef());
        });
    }

    public void changeCondition(Scope scope, long ruleId, boolean confirm) {
        db.change(scope, () -> {
            var row = db.required("""
                    SELECT r.* FROM doctoral_screening_rule r JOIN admission_catalog_entry c ON c.catalog_entry_id = r.catalog_entry_id
                    WHERE r.screening_rule_id = ? AND r.batch_code = ? AND c.training_unit_code = ?
                    """, ruleId, scope.batchId(), scope.unitId());
            rules.catalog(scope, id(row, "catalog_entry_id"));
            var status = string(row, "condition_status");
            if (confirm && "CONFIRMED".equals(status) || !confirm && "DISABLED".equals(status)) return null;
            if (confirm) {
                if (!"DRAFT".equals(status)) throw conflict("只有草拟入围条件可以确认");
                db.update("""
                        UPDATE doctoral_screening_rule SET condition_status = 'DISABLED'
                        WHERE catalog_entry_id = ? AND batch_code = ? AND condition_status = 'CONFIRMED'
                        """, id(row, "catalog_entry_id"), scope.batchId());
                db.update("""
                        UPDATE doctoral_screening_rule SET condition_status = 'CONFIRMED', confirmed_by = ?, confirmed_at = CURRENT_TIMESTAMP
                        WHERE screening_rule_id = ?
                        """, scope.actorId(), ruleId);
            } else {
                if (!"CONFIRMED".equals(status)) throw conflict("只有已确认入围条件可以停用");
                db.update("UPDATE doctoral_screening_rule SET condition_status = 'DISABLED' WHERE screening_rule_id = ?", ruleId);
            }
            return null;
        });
    }

    public long review(Scope scope, long applicationId, MaterialReview input) {
        requiredText(input.evidence(), 255, "材料评议依据或未通过原因");
        if (input.result() == Review.PASSED && input.score() == null) throw invalid("通过材料评议时须登记材料评议分");
        return db.change(scope, () -> {
            var a = application(scope, applicationId);
            if (input.materialVersion() != number(a, "material_version")) throw conflict("材料已有新批次，请按最新批次评议");
            var prior = db.one("""
                    SELECT review_id, material_batch_version, material_review_result, review_score, review_note
                    FROM doctoral_material_review WHERE application_id = ? ORDER BY review_version DESC LIMIT 1
                    """, applicationId);
            if (prior.isPresent() && number(prior.get(), "material_batch_version") == input.materialVersion()) {
                var old = prior.get();
                var score = (BigDecimal) old.get("review_score");
                if (input.result().name().equals(old.get("material_review_result")) && input.evidence().equals(old.get("review_note"))
                        && (score == input.score() || score != null && input.score() != null && score.compareTo(input.score()) == 0)) {
                    return id(old, "review_id");
                }
                throw conflict("该材料批次已有评议结论，更正须接收下一批材料");
            }
            int next = number(db.required("""
                    SELECT COALESCE(MAX(review_version),0)+1 AS next_no FROM doctoral_material_review WHERE application_id = ?
                    """, applicationId), "next_no");
            return db.insert("""
                    INSERT INTO doctoral_material_review (application_id, review_version, material_batch_version,
                         material_review_result, review_score, reviewed_by, reviewed_at, shortlist_status, review_note)
                    VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, ?)
                    """, applicationId, next, input.materialVersion(), input.result().name(), input.score(),
                    scope.actorId(), input.result() == Review.PASSED ? "PENDING" : "NOT_SHORTLISTED", input.evidence());
        });
    }

    public void shortlist(Scope scope, long applicationId, Shortlist input) {
        requiredText(input.evidence(), 255, "入围办理依据或未入围原因");
        db.change(scope, () -> {
            var a = application(scope, applicationId);
            var review = currentReview(a, input.reviewId());
            if (!"PASSED".equals(review.get("material_review_result"))) throw conflict("材料评议通过后才能作出入围决定");
            var condition = db.required("""
                    SELECT * FROM doctoral_screening_rule WHERE screening_rule_id = ? AND catalog_entry_id = ?
                      AND batch_code = ? AND condition_status = 'CONFIRMED'
                    """, input.ruleId(), id(a, "catalog_entry_id"), scope.batchId());
            String next = input.shortlisted() ? "SHORTLISTED" : "NOT_SHORTLISTED";
            if (!"PENDING".equals(review.get("shortlist_status"))) {
                if (id(review, "screening_rule_id") == input.ruleId() && next.equals(review.get("shortlist_status"))
                        && db.one("SELECT review_id FROM m4_doctoral_shortlist_evidence WHERE review_id = ? AND source_ref = ?",
                        input.reviewId(), input.evidence()).isPresent()) return null;
                throw conflict("当前评议版本已有入围决定");
            }
            if (input.shortlisted()) {
                if (!input.conditionsMet() || ((BigDecimal) review.get("review_score"))
                        .compareTo((BigDecimal) condition.get("minimum_review_score")) < 0) {
                    throw conflict("材料评议分或其他入围条件尚未满足");
                }
                int count = number(db.required("""
                        SELECT COUNT(*) AS used FROM doctoral_material_review r JOIN doctoral_application a ON a.application_id = r.application_id
                        WHERE a.catalog_entry_id = ? AND a.batch_code = ? AND r.shortlist_status = 'SHORTLISTED'
                          AND r.review_version = (SELECT MAX(v.review_version) FROM doctoral_material_review v WHERE v.application_id = a.application_id)
                          AND r.material_batch_version = (SELECT MAX(v.material_batch_version) FROM doctoral_application_material v WHERE v.application_id = a.application_id)
                        """, id(a, "catalog_entry_id"), scope.batchId()), "used");
                if (count >= number(condition, "max_shortlist_count")) throw conflict("已达到入围人数上限");
            }
            db.update("""
                    UPDATE doctoral_material_review SET screening_rule_id = ?, shortlist_status = ?, shortlisted_at = CURRENT_TIMESTAMP
                    WHERE review_id = ?
                    """, input.ruleId(), next, input.reviewId());
            db.update("""
                    INSERT INTO m4_doctoral_shortlist_evidence (review_id, source_ref, actor_id) VALUES (?, ?, ?)
                    """, input.reviewId(), input.evidence(), scope.actorId());
            return null;
        });
    }

    public long assessment(Scope scope, long applicationId, Assessment input) {
        requiredText(input.schemeRef(), 255, "综合考核方案和成绩依据");
        if (input.result() == Exam.ABSENT ? !input.components().isEmpty() : input.components().isEmpty()) {
            throw invalid("缺考不能登记分项，参加综合考核须填写分项成绩");
        }
        var codes = new HashSet<String>();
        var total = BigDecimal.ZERO;
        var limit = BigDecimal.ZERO;
        for (var item : input.components()) {
            if (!codes.add(requiredText(item.code(), 32, "考核分项编号")) || item.score().compareTo(item.maxScore()) > 0) {
                throw invalid("考核分项重复或分数超过分项满分");
            }
            total = total.add(item.score());
            limit = limit.add(item.maxScore());
        }
        if (input.result() != Exam.ABSENT && limit.compareTo(new BigDecimal("100")) != 0) {
            throw invalid("课程综合考核分项满分须合计 100");
        }
        var score = input.result() == Exam.ABSENT ? null : total;
        return db.change(scope, () -> {
            var a = application(scope, applicationId);
            var review = currentReview(a, input.reviewId());
            if (!"SHORTLISTED".equals(review.get("shortlist_status"))) throw conflict("当前材料版本未入围");
            db.required("""
                    SELECT screening_rule_id FROM doctoral_screening_rule WHERE screening_rule_id = ? AND condition_status = 'CONFIRMED'
                    """, id(review, "screening_rule_id"));
            int last = number(db.required("""
                    SELECT COALESCE(MAX(assessment_version),0) AS last_no FROM doctoral_assessment WHERE review_id = ?
                    """, input.reviewId()), "last_no");
            if (last != input.expectedVersion()) throw conflict("综合考核已有新版本，请刷新后再登记");
            long id = db.insert("""
                    INSERT INTO doctoral_assessment (review_id, assessment_version, exam_batch_code, scheme_ref,
                       assessment_score, assessment_result, verified_by, verified_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                    """, input.reviewId(), last + 1, scope.batchId(), input.schemeRef(), score, input.result().name(), scope.actorId());
            for (var item : input.components()) {
                db.update("""
                        INSERT INTO doctoral_assessment_component (assessment_id, component_code, score, max_score)
                        VALUES (?, ?, ?, ?)
                        """, id, item.code(), item.score(), item.maxScore());
            }
            return id;
        });
    }

    private Map<String,Object> currentReview(Map<String,Object> application, long reviewId) {
        if (application.get("review_id") == null || id(application, "review_id") != reviewId) {
            throw conflict("材料评议已有新版本，请核对最新批次");
        }
        var review = db.required("SELECT * FROM doctoral_material_review WHERE review_id = ?", reviewId);
        if (number(review, "material_batch_version") != number(application, "material_version")) {
            throw conflict("旧材料的评议结论不能用于新材料批次");
        }
        return review;
    }
}
