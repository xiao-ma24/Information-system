package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;

import com.group13.postgraduate.modules.m4.model.dto.M4CatalogRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class M4CatalogService {
    private static final String QUALIFICATIONS = """
            SELECT q.*, s.revision_no,
               NOT EXISTS (SELECT 1 FROM m4_qualification_scope older
                    WHERE older.batch_code = s.batch_code AND older.source_qualification_no = s.source_qualification_no
                        AND older.revision_no > s.revision_no) AS current_version
            FROM tutor_qualification q JOIN m4_qualification_scope s ON s.qualification_id = q.qualification_id
            WHERE q.training_unit_code = ? AND s.batch_code = ?
            """;
    private static final String CATALOGS = """
            SELECT c.*, r.reference_id, r.publication_status, r.reference_version,
                CASE WHEN c.catalog_entry_id = (SELECT MAX(v.catalog_entry_id)
                    FROM admission_catalog_entry v WHERE v.entry_code = c.entry_code) THEN 1 ELSE 0 END AS latest_version
            FROM admission_catalog_entry c JOIN m4_catalog_scope s ON s.catalog_entry_id = c.catalog_entry_id
            LEFT JOIN annual_admission_reference r ON r.catalog_entry_id = c.catalog_entry_id
                AND r.reference_version = (SELECT MAX(v.reference_version) FROM annual_admission_reference v
                                            WHERE v.catalog_entry_id = c.catalog_entry_id)
            WHERE c.training_unit_code = ? AND s.batch_code = ?
            """;
    private final M4WorkflowStore db;
    private final M4RulesService rules;

    public M4CatalogService(M4WorkflowStore db, M4RulesService rules) {
        this.db = db;
        this.rules = rules;
    }

    public List<Map<String,Object>> qualifications(Scope scope) {
        return db.rows(QUALIFICATIONS + " ORDER BY q.source_qualification_no, s.revision_no DESC",
                scope.unitId(), scope.batchId());
    }

    public long receiveQualification(Scope scope, Qualification input) {
        requiredText(input.sourceNo(), 64, "来源资格编号");
        requiredText(input.tutorId(), 32, "导师标识");
        requiredText(input.majorCode(), 32, "招生专业代码");
        var direction = optional(input.directionCode(), 32, "招生方向代码");
        try {
            return db.change(scope, () -> {
                var previous = db.one(QUALIFICATIONS + " AND q.source_qualification_no = ?"
                        + " ORDER BY s.revision_no DESC LIMIT 1", scope.unitId(), scope.batchId(), input.sourceNo());
                if (previous.isPresent()) {
                    var old = previous.get();
                    int revision = number(old, "revision_no");
                    if (input.sourceVersion() == revision && sameQualification(old, input, direction)) {
                        return id(old, "qualification_id");
                    }
                    if (input.sourceVersion() <= revision) throw conflict("导师资格来源版本较旧或同版本内容冲突");
                    if (!input.tutorId().equals(old.get("tutor_id")) || input.admissionYear() != number(old, "admission_year")
                            || !input.majorCode().equals(old.get("major_code")) || !Objects.equals(direction, old.get("research_direction_code"))
                            || !input.education().name().equals(old.get("education_level"))
                            || !input.degree().name().equals(old.get("degree_type"))
                            || !input.studyMode().name().equals(old.get("study_mode"))) {
                        throw conflict("导师或适用范围已变化，请提供独立的来源资格编号");
                    }
                } else if (input.status() == QualificationStatus.REVOKED) {
                    throw conflict("找不到要撤销的来源资格");
                }
                long id = db.nextArtifactId();
                db.update("""
                        INSERT INTO tutor_qualification (qualification_id, tutor_id, academic_title,
                            admission_year, training_unit_code, major_code, research_direction_code,
                            education_level, degree_type, study_mode, qualification_status, post_grade,
                            source_qualification_no, source_version)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, id, input.tutorId(), input.academicTitle().name(), input.admissionYear(),
                        scope.unitId(), input.majorCode(), direction, input.education().name(), input.degree().name(),
                        input.studyMode().name(), input.status().name(), input.postGrade(), input.sourceNo(), input.sourceVersion().toString());
                db.update("""
                        INSERT INTO m4_qualification_scope (qualification_id, batch_code, source_qualification_no, revision_no)
                        VALUES (?, ?, ?, ?)
                        """, id, scope.batchId(), input.sourceNo(), input.sourceVersion());
                return id;
            });
        } catch (DuplicateKeyException error) {
            throw conflict("来源资格编号及版本重复，请核对来源");
        }
    }

    private boolean sameQualification(Map<String,Object> old, Qualification input, String direction) {
        return input.tutorId().equals(old.get("tutor_id")) && input.admissionYear() == number(old, "admission_year")
                && input.majorCode().equals(old.get("major_code")) && Objects.equals(direction, old.get("research_direction_code"))
                && input.education().name().equals(old.get("education_level")) && input.degree().name().equals(old.get("degree_type"))
                && input.studyMode().name().equals(old.get("study_mode")) && input.status().name().equals(old.get("qualification_status"))
                && input.academicTitle().name().equals(old.get("academic_title")) && input.postGrade() == number(old, "post_grade");
    }

    public List<Map<String,Object>> catalogs(Scope scope) {
        return db.rows(CATALOGS + " ORDER BY c.entry_code, c.version_no DESC", scope.unitId(), scope.batchId());
    }

    public List<Map<String,Object>> actions(Scope scope, long catalogId) {
        rules.catalog(scope, catalogId);
        return db.rows("SELECT * FROM catalog_entry_action WHERE catalog_entry_id = ? ORDER BY action_no", catalogId);
    }

    public long createCatalog(Scope scope, Catalog input) {
        requiredText(input.entryCode(), 64, "目录编号");
        requiredText(input.majorCode(), 32, "招生专业代码");
        requiredText(input.majorName(), 100, "专业名称");
        var direction = optional(input.directionCode(), 32, "招生方向代码");
        var directionName = optional(input.directionName(), 100, "招生方向名称");
        if ((direction == null) != (directionName == null) || (input.plannedQuota() == null) == (input.quotaOwnerId() == null)
                || (input.quotaOwnerId() != null && direction == null)) {
            throw invalid("方向代码与名称须同时填写，目录拟招人数和共享归属须择一填写");
        }
        try {
            return db.change(scope, () -> {
                var previous = db.one("SELECT catalog_entry_id, version_no FROM admission_catalog_entry WHERE entry_code = ?"
                        + " ORDER BY version_no DESC LIMIT 1", input.entryCode());
                int version = 1;
                if (previous.isPresent()) {
                    if (!Objects.equals(input.previousId(), id(previous.get(), "catalog_entry_id"))) {
                        throw conflict("目录编号已有现行版本，修订须引用最新版本");
                    }
                    var old = rules.catalog(scope, input.previousId());
                    if (!List.of("RETURNED", "APPROVED").contains(string(old, "catalog_status"))
                            || !sameProgramme(old, input) || !Objects.equals(direction, old.get("research_direction_code"))) {
                        throw conflict("只能修订退回或已审定的同一范围目录");
                    }
                    version = number(old, "version_no") + 1;
                } else if (input.previousId() != null) {
                    throw conflict("修订目录的来源版本不存在");
                }
                ensureQuota(scope, input, direction);
                long id = db.nextArtifactId();
                db.update("""
                        INSERT INTO admission_catalog_entry (catalog_entry_id, entry_code, version_no, admission_year,
                            training_unit_code, major_code, major_name, research_direction_code, research_direction_name,
                            education_level, degree_type, study_mode, planned_quota, quota_owner_entry_id, catalog_status)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'DRAFT')
                        """, id, input.entryCode(), version, input.admissionYear(), scope.unitId(), input.majorCode(),
                        input.majorName(), direction, directionName, input.education().name(), input.degree().name(),
                        input.studyMode().name(), input.plannedQuota(), input.quotaOwnerId());
                db.update("INSERT INTO m4_catalog_scope (catalog_entry_id, batch_code) VALUES (?, ?)", id, scope.batchId());
                return id;
            });
        } catch (DuplicateKeyException error) {
            throw conflict("目录编号或版本已存在");
        }
    }

    private void ensureQuota(Scope scope, Catalog input, String direction) {
        if (input.quotaOwnerId() != null) {
            var owner = rules.catalog(scope, input.quotaOwnerId());
            if (!sameProgramme(owner, input) || !"APPROVED".equals(owner.get("catalog_status"))
                    || owner.get("research_direction_code") != null || owner.get("quota_owner_entry_id") != null
                    || owner.get("planned_quota") == null) {
                throw invalid("共享方向须引用同范围已审定且直接有名额的专业条目");
            }
        }
        var sibling = db.rows("""
                SELECT c.entry_code, c.research_direction_code, c.quota_owner_entry_id
                FROM admission_catalog_entry c JOIN m4_catalog_scope s ON s.catalog_entry_id = c.catalog_entry_id
                WHERE c.training_unit_code = ? AND s.batch_code = ? AND c.admission_year = ? AND c.major_code = ?
                    AND c.education_level = ? AND c.degree_type = ? AND c.study_mode = ? AND c.entry_code <> ?
                    AND c.catalog_status <> 'RETURNED' AND c.version_no = (SELECT MAX(v.version_no)
                        FROM admission_catalog_entry v WHERE v.entry_code = c.entry_code)
                """, scope.unitId(), scope.batchId(), input.admissionYear(), input.majorCode(), input.education().name(),
                input.degree().name(), input.studyMode().name(), input.entryCode());
        for (var item : sibling) {
            var otherDirection = item.get("research_direction_code");
            var otherOwner = item.get("quota_owner_entry_id");
            if (Objects.equals(direction, otherDirection)) throw conflict("相同方向已有目录条目");
            boolean newOwnDirection = direction != null && input.quotaOwnerId() == null;
            boolean otherOwnDirection = otherDirection != null && otherOwner == null;
            if (newOwnDirection != otherOwnDirection) {
                throw conflict("同一专业范围不能同时使用专业共享名额和方向独立份额");
            }
        }
    }

    public void decide(Scope scope, long catalogId, Decision input) {
        requiredText(input.sourceRef(), 255, "目录办理依据");
        db.change(scope, () -> {
            var current = latestCatalog(scope, catalogId);
            String status = string(current, "catalog_status");
            var permission = switch (input.action()) {
                case SUBMIT -> Operation.CATALOG_DRAFT;
                case PRECHECK -> Operation.CATALOG_PRECHECK;
                case APPROVE -> Operation.CATALOG_APPROVE;
                case RETURN -> "PRECHECKED".equals(status) ? Operation.CATALOG_APPROVE : Operation.CATALOG_PRECHECK;
            };
            db.requireOperation(scope, permission);
            String next = switch (input.action()) {
                case SUBMIT -> "DRAFT".equals(status) ? "SUBMITTED" : null;
                case PRECHECK -> "SUBMITTED".equals(status) ? "PRECHECKED" : null;
                case APPROVE -> "PRECHECKED".equals(status) ? "APPROVED" : null;
                case RETURN -> List.of("SUBMITTED", "PRECHECKED").contains(status) ? "RETURNED" : null;
            };
            if (next == null) throw conflict("当前目录状态不能执行此办理动作");
            db.update("UPDATE admission_catalog_entry SET catalog_status = ? WHERE catalog_entry_id = ?", next, catalogId);
            int sequence = number(db.required("""
                    SELECT COALESCE(MAX(action_no), 0) + 1 AS next_no FROM catalog_entry_action WHERE catalog_entry_id = ?
                    """, catalogId), "next_no");
            db.update("""
                    INSERT INTO catalog_entry_action (catalog_entry_id, action_no, action_type, actor_id,
                        acted_at, document_ref, action_note) VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, ?, ?)
                    """, catalogId, sequence, input.action().name(), scope.actorId(),
                    input.action() == CatalogAction.RETURN ? null : input.sourceRef(),
                    input.action() == CatalogAction.RETURN ? input.sourceRef() : null);
            return null;
        });
    }

    public long publish(Scope scope, long catalogId, Publication input) {
        return db.change(scope, () -> {
            var catalog = latestCatalog(scope, catalogId);
            if (!"APPROVED".equals(catalog.get("catalog_status"))) throw conflict("只有已审定目录可发布");
            if (new HashSet<>(input.qualificationIds()).size() != input.qualificationIds().size()) {
                throw invalid("发布名单含重复资格记录");
            }
            var tutors = new HashSet<String>();
            for (long id : input.qualificationIds()) {
                var q = db.required(QUALIFICATIONS + " AND q.qualification_id = ?", scope.unitId(), scope.batchId(), id);
                if (!M4NominationLookup.flag(q, "current_version") || !"VALID".equals(q.get("qualification_status"))
                        || !matchesCatalog(q, catalog) || !tutors.add(string(q, "tutor_id"))) {
                    throw conflict("导师资格已失效、重复或与目录范围不符");
                }
            }
            int version = number(db.required("""
                    SELECT COALESCE(MAX(reference_version), 0) + 1 AS next_no FROM annual_admission_reference
                    WHERE catalog_entry_id = ?
                    """, catalogId), "next_no");
            db.update("""
                    UPDATE annual_admission_reference SET publication_status = 'REPLACED'
                    WHERE publication_status = 'PUBLISHED' AND catalog_entry_id IN (
                        SELECT catalog_entry_id FROM admission_catalog_entry WHERE entry_code = ?)
                    """, string(catalog, "entry_code"));
            long referenceId = db.nextArtifactId();
            db.update("""
                    INSERT INTO annual_admission_reference (reference_id, catalog_entry_id, reference_version,
                        publication_status, published_by, published_at) VALUES (?, ?, ?, 'PUBLISHED', ?, CURRENT_TIMESTAMP)
                    """, referenceId, catalogId, version, scope.actorId());
            for (long q : input.qualificationIds()) {
                db.update("INSERT INTO annual_reference_tutor (reference_id, qualification_id) VALUES (?, ?)", referenceId, q);
            }
            return referenceId;
        });
    }

    public void withdraw(Scope scope, long catalogId) {
        db.change(scope, () -> {
            rules.catalog(scope, catalogId);
            if (db.update("""
                    UPDATE annual_admission_reference SET publication_status = 'WITHDRAWN'
                    WHERE catalog_entry_id = ? AND publication_status = 'PUBLISHED'
                    """, catalogId) == 0) throw conflict("该目录没有可以撤回的现行发布");
            return null;
        });
    }

    private Map<String,Object> latestCatalog(Scope scope, long id) {
        var item = db.required(CATALOGS + " AND c.catalog_entry_id = ?", scope.unitId(), scope.batchId(), id);
        if (!M4NominationLookup.flag(item, "latest_version")) throw conflict("请办理目录最新版本");
        return item;
    }

    private boolean sameProgramme(Map<String,Object> row, Catalog input) {
        return number(row, "admission_year") == input.admissionYear() && input.majorCode().equals(row.get("major_code"))
                && input.education().name().equals(row.get("education_level")) && input.degree().name().equals(row.get("degree_type"))
                && input.studyMode().name().equals(row.get("study_mode"));
    }

    private static boolean matchesCatalog(Map<String,Object> q, Map<String,Object> c) {
        return List.of("admission_year", "training_unit_code", "major_code", "research_direction_code",
                    "education_level", "degree_type", "study_mode").stream().allMatch(key -> Objects.equals(q.get(key), c.get(key)));
    }

    private static String optional(String text, int limit, String label) {
        return text == null || text.isBlank() ? null : requiredText(text, limit, label);
    }
}
