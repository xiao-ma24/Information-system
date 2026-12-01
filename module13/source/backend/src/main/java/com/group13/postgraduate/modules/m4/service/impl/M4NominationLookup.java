package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;

import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("auth-mysql & cloud-mysql")
public class M4NominationLookup {
    private static final String ASSOCIATED = """
            JOIN admission_catalog_entry c ON c.catalog_entry_id = a.catalog_entry_id
            JOIN admission_rule rule ON rule.rule_id = n.rule_id
            JOIN annual_admission_reference r ON r.reference_id = n.reference_id
            JOIN m4_nomination_plan gp ON gp.nomination_id = n.nomination_id AND gp.nomination_level = ?
            JOIN m4_actual_plan ap ON ap.plan_id = gp.plan_id
            WHERE c.training_unit_code = ? AND a.batch_code = ? AND a.source_system = 'COURSE_MOCK'
            """;

    private static final String BASIS = """
            a.candidate_id, a.application_id, a.admission_year, a.catalog_entry_id,
            c.major_name, n.nomination_id, n.evaluation_version, n.evaluation_score, n.rank_no, n.ranking_group,
            n.decision, n.review_result, n.publication_ref, n.rule_id, n.reference_id, ap.plan_id, ap.plan_group,
            ap.capacity, ap.catalog_entry_id AS plan_catalog_id,
            (r.catalog_entry_id = c.catalog_entry_id AND r.publication_status = 'PUBLISHED'
                AND rule.rule_status = 'APPROVED' AND rule.catalog_entry_id = c.catalog_entry_id
                AND rule.batch_code = a.batch_code
                AND ap.catalog_entry_id = COALESCE(c.quota_owner_entry_id, c.catalog_entry_id) AND ap.batch_code = a.batch_code
                AND ap.version_no = (SELECT MAX(p.version_no) FROM m4_actual_plan p
                    WHERE p.catalog_entry_id = ap.catalog_entry_id AND p.batch_code = ap.batch_code AND p.plan_group = ap.plan_group)
                AND EXISTS (SELECT 1 FROM annual_reference_tutor rt JOIN tutor_qualification t
                    ON rt.qualification_id = t.qualification_id
                    JOIN m4_qualification_scope qs ON qs.qualification_id = t.qualification_id AND qs.batch_code = a.batch_code
                    WHERE rt.reference_id = r.reference_id AND t.qualification_status = 'VALID'
                    AND NOT EXISTS (SELECT 1 FROM m4_qualification_scope newer WHERE newer.batch_code = qs.batch_code
                        AND newer.source_qualification_no = qs.source_qualification_no AND newer.revision_no > qs.revision_no)
                    AND t.admission_year = c.admission_year AND t.training_unit_code = c.training_unit_code
                    AND t.major_code = c.major_code AND t.education_level = c.education_level
                    AND t.degree_type = c.degree_type AND t.study_mode = c.study_mode
                    AND (t.research_direction_code = c.research_direction_code
                         OR (t.research_direction_code IS NULL AND c.research_direction_code IS NULL)))) AS basis_ready,
            EXISTS (SELECT 1 FROM m4_nomination_evidence e
                WHERE e.nomination_id=n.nomination_id AND e.nomination_level=gp.nomination_level
                AND e.action_code='PRECHECK') AS prechecked,
            EXISTS (SELECT 1 FROM m4_nomination_evidence e
                WHERE e.nomination_id=n.nomination_id AND e.nomination_level=gp.nomination_level
                AND e.action_code='UPSTREAM_REVIEW') AS upstream_ready
            """;

    private static final String MASTER = "SELECT " + BASIS + """
            , a.selection_category,
            (a.review_status = 'PASSED' AND s.retest_result = 'QUALIFIED' AND s.verified_at IS NOT NULL
              AND rule.selection_category = a.selection_category
              AND (a.selection_category = 'MASTER_FIRST' OR a.retest_confirmed_at IS NOT NULL)
              AND s.score_version = (SELECT MAX(v.score_version) FROM master_score_record v
                  WHERE v.application_id = a.application_id)) AS assessment_ready,
            (n.evaluation_version = (SELECT MAX(v.evaluation_version) FROM master_nomination v
                WHERE v.application_id = a.application_id)) AS current_nomination
            FROM master_nomination n
            JOIN master_retest_application a ON a.application_id = n.application_id
            JOIN master_score_record s ON s.score_record_id = n.score_record_id
            """ + ASSOCIATED;

    private static final String DOCTOR = "SELECT " + BASIS + """
            , 'DOCTORAL_GENERAL' AS selection_category,
            (s.assessment_result = 'QUALIFIED' AND s.verified_at IS NOT NULL AND rule.selection_category = 'DOCTORAL_GENERAL'
              AND mr.material_review_result = 'PASSED' AND mr.shortlist_status = 'SHORTLISTED'
              AND sr.condition_status = 'CONFIRMED'
              AND sr.catalog_entry_id = a.catalog_entry_id AND sr.batch_code = a.batch_code
              AND mr.review_version = (SELECT MAX(v.review_version) FROM doctoral_material_review v
                  WHERE v.application_id = a.application_id)
              AND mr.material_batch_version = (SELECT MAX(v.material_batch_version) FROM doctoral_application_material v
                  WHERE v.application_id = a.application_id)
              AND s.assessment_version = (SELECT MAX(v.assessment_version) FROM doctoral_assessment v
                  WHERE v.review_id = mr.review_id)) AS assessment_ready,
            (n.nomination_id = (SELECT MAX(v.nomination_id) FROM doctoral_nomination v
                JOIN doctoral_assessment x ON x.assessment_id = v.assessment_id
                JOIN doctoral_material_review y ON y.review_id = x.review_id WHERE y.application_id = a.application_id))
                  AS current_nomination
            FROM doctoral_nomination n
            JOIN doctoral_assessment s ON s.assessment_id = n.assessment_id
            JOIN doctoral_material_review mr ON mr.review_id = s.review_id
            JOIN doctoral_screening_rule sr ON sr.screening_rule_id = mr.screening_rule_id
            JOIN doctoral_application a ON a.application_id = mr.application_id
            """ + ASSOCIATED;

    private final M4WorkflowStore db;

    public M4NominationLookup(M4WorkflowStore db) {
        this.db = db;
    }

    public List<Map<String, Object>> list(Scope scope, Level level) {
        return db.rows(query(level) + " ORDER BY a.candidate_id, n.nomination_id DESC",
                level.name(), scope.unitId(), scope.batchId());
    }

    public Map<String, Object> find(Scope scope, Level level, long nominationId) {
        return db.required(query(level) + " AND n.nomination_id = ?",
                level.name(), scope.unitId(), scope.batchId(), nominationId);
    }

    public void requireActiveBasis(Map<String, Object> row) {
        if (!flag(row, "current_nomination") || !flag(row, "assessment_ready") || !flag(row, "basis_ready")) {
            throw conflict("当前评定的成绩、目录、资格或计划版本已变化，请复核并重新评定");
        }
    }

    public void requirePrechecked(Level level, Map<String, Object> row) {
        if (!flag(row, "prechecked")) {
            throw conflict(level == Level.MASTER ? "须先登记招生办审核通过" : "须先登记培养单位审核通过");
        }
    }

    public Long acceptedConfirmation(Level level, Map<String, Object> row) {
        if (level == Level.DOCTOR || "MASTER_FIRST".equals(string(row, "selection_category"))) {
            return null;
        }
        var result = db.one("""
                SELECT confirmation_id, response_status, sent_at, responded_at, confirm_deadline
                FROM master_pending_admission_confirmation
                WHERE nomination_id = ? AND source_system = ?
                ORDER BY sent_at DESC, confirmation_id DESC LIMIT 1
                """, id(row, "nomination_id"), confirmationSource(string(row, "selection_category")))
                .orElseThrow(() -> conflict("当前评定缺少待录取确认"));
        var response = time(result, "responded_at");
        var deadline = time(result, "confirm_deadline");
        if (!"ACCEPTED".equals(string(result, "response_status")) || response == null
                || response.isBefore(time(result, "sent_at")) || (deadline != null && response.isAfter(deadline))) {
            throw conflict("当前待录取通知未取得有效接受");
        }
        return id(result, "confirmation_id");
    }

    public static String confirmationSource(String category) {
        return switch (category) {
            case "MASTER_EXEMPT" -> "COURSE_MOCK_EXEMPT";
            case "MASTER_TRANSFER" -> "COURSE_MOCK_TRANSFER";
            default -> throw invalid("当前类别没有待录取接受环节");
        };
    }

    public static boolean flag(Map<String, Object> row, String key) {
        var value = row.get(key);
        return Boolean.TRUE.equals(value) || (value instanceof Number n && n.intValue() != 0);
    }

    private static String query(Level level) {
        return level == Level.MASTER ? MASTER : DOCTOR;
    }
}
