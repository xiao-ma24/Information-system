package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;

import com.group13.postgraduate.modules.m4.model.dto.M4MasterIntake;
import com.group13.postgraduate.modules.m4.model.dto.M4NominationRequests.Category;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class M4MasterIntakeService {
    private final M4WorkflowStore db;
    private final M4RulesService rules;

    public M4MasterIntakeService(M4WorkflowStore db, M4RulesService rules) {
        this.db = db;
        this.rules = rules;
    }

    public long receive(Scope scope, M4MasterIntake input) {
        requiredText(input.sourceApplicationNo(), 64, "来源志愿编号");
        requiredText(input.candidateId(), 32, "来源考生标识");
        requiredText(input.materialRef(), 255, "资格材料及名单依据");
        if (input.category() == Category.DOCTORAL_GENERAL
                || input.category() == Category.MASTER_FIRST && input.retestConfirmedAt() != null) {
            throw invalid("一志愿、调剂和推免分别接收复试名单，只有调剂和推免登记复试确认时间");
        }
        var submitted = submittedDescriptions(input.submittedMaterials());

        return db.change(scope, () -> {
            var catalog = rules.catalog(scope, input.catalogEntryId());
            if (!"MASTER".equals(catalog.get("education_level"))) throw invalid("硕士复试名单须对应硕士目录");
            rules.publishedReference(scope, input.catalogEntryId());
            int year = number(catalog, "admission_year");
            var previous = db.one("""
                    SELECT a.*, c.training_unit_code FROM master_retest_application a
                    JOIN admission_catalog_entry c ON c.catalog_entry_id = a.catalog_entry_id
                    WHERE a.admission_year = ? AND a.source_system = 'COURSE_MOCK' AND a.selection_category = ?
                      AND a.batch_code = ? AND a.source_application_no = ?
                    FOR UPDATE
                    """, year, input.category().name(), scope.batchId(), input.sourceApplicationNo());

            long applicationId;
            if (previous.isEmpty()) {
                if (input.materialVersion() != 1) throw invalid("新申请的首个材料版本须为 1");
                applicationId = db.nextArtifactId();
                db.update("""
                        INSERT INTO master_retest_application (application_id, source_system, source_application_no,
                            admission_year, candidate_id, selection_category, batch_code, catalog_entry_id,
                            retest_confirmed_at, review_status)
                        VALUES (?, 'COURSE_MOCK', ?, ?, ?, ?, ?, ?, ?, 'PENDING')
                        """, applicationId, input.sourceApplicationNo(), year, input.candidateId(), input.category().name(),
                        scope.batchId(), input.catalogEntryId(), input.retestConfirmedAt());
            } else {
                var item = previous.get();
                if (!scope.unitId().equals(item.get("training_unit_code")) || !input.candidateId().equals(item.get("candidate_id"))
                        || input.catalogEntryId() != id(item, "catalog_entry_id")
                        || item.get("retest_confirmed_at") != null && !Objects.equals(input.retestConfirmedAt(), time(item, "retest_confirmed_at"))) {
                    throw conflict("来源志愿编号的考生、目录或既有确认与接收资料冲突");
                }
                applicationId = id(item, "application_id");
                var priorMaterial = db.one("""
                        SELECT version_no, material_ref FROM master_retest_material WHERE application_id = ?
                        AND material_code = 'ELIGIBILITY' ORDER BY version_no DESC LIMIT 1
                        """, applicationId);
                var currentVersion = priorMaterial.map(row -> number(row, "version_no")).orElse(0);
                if (input.materialVersion() == currentVersion && priorMaterial.isPresent()
                        && input.materialRef().equals(priorMaterial.get().get("material_ref"))) {
                    if (input.submittedMaterials() != null && !submitted.equals(savedDescriptions(applicationId, currentVersion))) {
                        throw conflict("考生提交材料已变动，请用下一版材料登记");
                    }
                    if (item.get("retest_confirmed_at") == null && input.retestConfirmedAt() != null) {
                        if (!"PENDING".equals(item.get("review_status"))) {
                            throw conflict("资格已有结论，请用下一版材料重新核验");
                        }
                        db.update("UPDATE master_retest_application SET retest_confirmed_at = ? WHERE application_id = ?",
                                input.retestConfirmedAt(), applicationId);
                    }
                    return applicationId;
                }
                if (input.materialVersion() != currentVersion + 1 || "PASSED".equals(item.get("review_status"))) {
                    throw conflict("补正材料须接续已有版本，已通过的资格依据予以保留");
                }
                db.update("""
                        UPDATE master_retest_application SET retest_confirmed_at = ?, review_status = 'PENDING',
                            reviewer_id = NULL, reviewed_at = NULL, review_note = NULL WHERE application_id = ?
                        """, input.retestConfirmedAt(), applicationId);
            }
            db.update("""
                    INSERT INTO master_retest_material (application_id, material_code, version_no, material_type,
                        material_ref, submitted_at, check_result)
                    VALUES (?, 'ELIGIBILITY', ?, 'AUTHORISED_RETEST_ROSTER', ?, CURRENT_TIMESTAMP, 'PENDING')
                    """, applicationId, input.materialVersion(), input.materialRef());
            if (!submitted.isEmpty()) {
                String suffix = applicationId + "-" + input.materialVersion();
                db.update("""
                        INSERT INTO m4_master_submitted_material (application_id, version_no,
                            retest_application_no, retest_application_description,
                            identity_material_no, identity_material_description,
                            enrollment_proof_no, enrollment_proof_description)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """, applicationId, input.materialVersion(),
                        submitted.containsKey("RETEST_APPLICATION") ? "复试表-" + suffix : null, submitted.get("RETEST_APPLICATION"),
                        submitted.containsKey("IDENTITY_PROOF") ? "身份材料-" + suffix : null, submitted.get("IDENTITY_PROOF"),
                        submitted.containsKey("ENROLLMENT_PROOF") ? "学籍证明-" + suffix : null, submitted.get("ENROLLMENT_PROOF"));
            }
            return applicationId;
        });
    }

    private static Map<String,String> submittedDescriptions(List<M4MasterIntake.SubmittedMaterial> materials) {
        Map<String,String> descriptions = new LinkedHashMap<>();
        if (materials == null) return descriptions;
        for (var material : materials) {
            String type = material.type().name();
            if (descriptions.containsKey(type)) throw invalid("同一版材料不能重复登记同类考生材料");
            String description = material.description() == null || material.description().isBlank()
                    ? null : requiredText(material.description().strip(), 255, "材料摘要");
            descriptions.put(type, description);
        }
        return descriptions;
    }

    private Map<String,String> savedDescriptions(long applicationId, int version) {
        Map<String,String> descriptions = new LinkedHashMap<>();
        db.one("""
                SELECT retest_application_no, retest_application_description, identity_material_no,
                    identity_material_description, enrollment_proof_no, enrollment_proof_description
                FROM m4_master_submitted_material
                WHERE application_id = ? AND version_no = ?
                """, applicationId, version).ifPresent(row -> {
            if (row.get("retest_application_no") != null) descriptions.put("RETEST_APPLICATION", (String) row.get("retest_application_description"));
            if (row.get("identity_material_no") != null) descriptions.put("IDENTITY_PROOF", (String) row.get("identity_material_description"));
            if (row.get("enrollment_proof_no") != null) descriptions.put("ENROLLMENT_PROOF", (String) row.get("enrollment_proof_description"));
        });
        return descriptions;
    }

    public record IntakeHistory(List<Map<String,Object>> materials, List<Map<String,Object>> reviews,
            List<Map<String,Object>> submittedMaterialVersions) {}

    public IntakeHistory history(Scope scope, long applicationId) {
        db.required("""
                SELECT a.application_id FROM master_retest_application a JOIN admission_catalog_entry c
                    ON c.catalog_entry_id = a.catalog_entry_id
                WHERE a.application_id = ? AND c.training_unit_code = ? AND a.batch_code = ?
                    AND a.source_system = 'COURSE_MOCK'
                """, applicationId, scope.unitId(), scope.batchId());
        return new IntakeHistory(db.rows("""
                SELECT version_no, material_ref, check_result FROM master_retest_material
                WHERE application_id = ? ORDER BY version_no DESC
                """, applicationId), db.rows("""
                SELECT review_status, review_note, reviewed_at FROM m4_master_eligibility_history
                WHERE application_id = ? ORDER BY history_id DESC
                """, applicationId), db.rows("""
                SELECT version_no, retest_application_no, retest_application_description,
                    identity_material_no, identity_material_description, enrollment_proof_no,
                    enrollment_proof_description, submitted_at
                FROM m4_master_submitted_material WHERE application_id = ?
                ORDER BY version_no DESC
                """, applicationId));
    }
}
