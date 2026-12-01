package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.modules.m4.model.dto.M4NominationRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class M4RulesService {
    private final M4WorkflowStore db;
    private final ObjectMapper mapper;

    public M4RulesService(M4WorkflowStore db, ObjectMapper mapper) {
        this.db = db;
        this.mapper = mapper;
    }

    public List<Map<String, Object>> publishedCatalog(Scope scope, Level level) {
        return db.rows("""
                SELECT c.catalog_entry_id, c.major_name, c.major_code, c.version_no, c.degree_type,
                    c.research_direction_code, c.research_direction_name,
                    c.planned_quota, c.quota_owner_entry_id, c.education_level, r.reference_id
                FROM admission_catalog_entry c
                JOIN m4_catalog_scope cs ON cs.catalog_entry_id = c.catalog_entry_id
                JOIN annual_admission_reference r ON r.catalog_entry_id = c.catalog_entry_id
                WHERE cs.batch_code = ? AND c.training_unit_code = ? AND c.education_level = ?
                    AND c.catalog_status = 'APPROVED' AND r.publication_status = 'PUBLISHED'
                ORDER BY c.major_name, c.catalog_entry_id
                """, scope.batchId(), scope.unitId(), cLevel(level));
    }

    public Map<String, Object> catalog(Scope scope, long id) {
        return db.required("""
                SELECT c.* FROM admission_catalog_entry c JOIN m4_catalog_scope s
                    ON s.catalog_entry_id = c.catalog_entry_id
                WHERE c.catalog_entry_id = ? AND c.training_unit_code = ? AND s.batch_code = ?
                """, id, scope.unitId(), scope.batchId());
    }

    public Map<String, Object> publishedReference(Scope scope, long catalogId) {
        catalog(scope, catalogId);
        return db.one("""
                SELECT r.reference_id, r.catalog_entry_id FROM annual_admission_reference r
                JOIN admission_catalog_entry c ON c.catalog_entry_id = r.catalog_entry_id
                WHERE r.catalog_entry_id = ? AND r.publication_status = 'PUBLISHED' AND c.catalog_status = 'APPROVED'
                    AND EXISTS (SELECT 1 FROM annual_reference_tutor rt JOIN tutor_qualification t
                        ON rt.qualification_id = t.qualification_id
                        JOIN m4_qualification_scope qs ON qs.qualification_id = t.qualification_id
                        WHERE rt.reference_id = r.reference_id AND t.qualification_status = 'VALID'
                            AND qs.batch_code = ?
                            AND NOT EXISTS (SELECT 1 FROM m4_qualification_scope newer
                                WHERE newer.batch_code = qs.batch_code AND newer.source_qualification_no = qs.source_qualification_no
                                  AND newer.revision_no > qs.revision_no)
                            AND t.admission_year = c.admission_year AND t.training_unit_code = c.training_unit_code
                            AND t.major_code = c.major_code AND t.education_level = c.education_level
                            AND t.degree_type = c.degree_type AND t.study_mode = c.study_mode
                            AND (t.research_direction_code = c.research_direction_code
                                 OR (t.research_direction_code IS NULL AND c.research_direction_code IS NULL)))
                """, catalogId, scope.batchId()).orElseThrow(() -> conflict("缺少已审定且关联有效导师资格的在用目录"));
    }

    public List<Map<String, Object>> rules(Scope scope, long catalogId) {
        requireCatalogView(scope, catalog(scope, catalogId));
        return db.rows("""
                SELECT * FROM admission_rule WHERE catalog_entry_id = ? AND batch_code = ?
                ORDER BY selection_category, version_no DESC
                """, catalogId, scope.batchId());
    }

    public long createRule(Scope scope, Rule input) {
        requiredText(input.sourceRef(), 255, "录取规则依据");
        var p = input.parameters();
        boolean needsInitial = input.category() == Category.MASTER_FIRST || input.category() == Category.MASTER_TRANSFER;
        if ((!needsInitial && (p.initialWeight().signum() != 0 || p.tieBreak() == TieBreak.INITIAL))
                || (needsInitial && p.maxInitial() == null)
                || p.minimumAssessment().compareTo(p.maxAssessment()) > 0
                || p.bonusLimit().signum() == 0 && !p.bonusCodes().isEmpty()
                || p.bonusLimit().signum() > 0 && (p.bonusCodes().isEmpty() || input.category() == Category.DOCTORAL_GENERAL)) {
            throw invalid("初试参数或考核最低分与选拔类别不符");
        }
        return db.change(scope, () -> {
            var catalog = catalog(scope, input.catalogEntryId());
            if (!cLevel(input.category() == Category.DOCTORAL_GENERAL ? Level.DOCTOR : Level.MASTER)
                    .equals(catalog.get("education_level"))) throw invalid("规则类别与目录培养层次不符");
            var next = number(db.required("""
                    SELECT COALESCE(MAX(version_no), 0) + 1 AS next_version FROM admission_rule
                    WHERE catalog_entry_id = ? AND batch_code = ? AND selection_category = ?
                    """, input.catalogEntryId(), scope.batchId(), input.category().name()), "next_version");
            try {
                return db.insert("""
                        INSERT INTO admission_rule (catalog_entry_id, selection_category, batch_code, version_no,
                            rule_parameters, rule_document_ref, rule_status) VALUES (?, ?, ?, ?, ?, ?, 'DRAFT')
                        """, input.catalogEntryId(), input.category().name(), scope.batchId(), next,
                        mapper.writeValueAsString(p), input.sourceRef());
            } catch (JsonProcessingException error) {
                throw invalid("无法保存录取规则参数");
            }
        });
    }

    public void changeRule(Scope scope, long ruleId, boolean approve) {
        db.change(scope, () -> {
            var rule = db.required("""
                    SELECT ar.* FROM admission_rule ar
                    JOIN admission_catalog_entry c ON c.catalog_entry_id = ar.catalog_entry_id
                    WHERE ar.rule_id = ? AND ar.batch_code = ? AND c.training_unit_code = ?
                    """, ruleId, scope.batchId(), scope.unitId());
            var status = string(rule, "rule_status");
            if (approve && "APPROVED".equals(status) || !approve && "DISABLED".equals(status)) return null;
            if (approve) {
                if (!"DRAFT".equals(status)) throw conflict("仅草拟规则可批准");
                db.update("""
                        UPDATE admission_rule SET rule_status = 'DISABLED' WHERE catalog_entry_id = ?
                            AND selection_category = ? AND batch_code = ? AND rule_status = 'APPROVED'
                        """, id(rule, "catalog_entry_id"), string(rule, "selection_category"), scope.batchId());
                db.update("""
                        UPDATE admission_rule SET rule_status = 'APPROVED', approved_by = ?, approved_at = CURRENT_TIMESTAMP
                        WHERE rule_id = ?
                        """, scope.actorId(), ruleId);
            } else {
                if (!"APPROVED".equals(status)) throw conflict("仅已批准规则可停用");
                db.update("UPDATE admission_rule SET rule_status = 'DISABLED' WHERE rule_id = ?", ruleId);
            }
            return null;
        });
    }

    public Map<String, Object> activeRule(Scope scope, long catalogId, Category category) {
        return db.one("""
                SELECT * FROM admission_rule WHERE catalog_entry_id = ? AND batch_code = ?
                    AND selection_category = ? AND rule_status = 'APPROVED'
                """, catalogId, scope.batchId(), category.name())
                .orElseThrow(() -> conflict("缺少适用于该目录、类别和批次的已批准录取规则"));
    }

    public Parameters parameters(Map<String, Object> rule) {
        try {
            return mapper.readValue(string(rule, "rule_parameters"), Parameters.class);
        } catch (JsonProcessingException error) {
            throw conflict("录取规则参数格式无效，请重新核对来源");
        }
    }

    public List<Map<String, Object>> plans(Scope scope, long catalogId) {
        requireCatalogView(scope, catalog(scope, catalogId));
        var owner = owner(scope, catalogId);
        return db.rows("""
                SELECT * FROM m4_actual_plan WHERE catalog_entry_id = ? AND batch_code = ?
                ORDER BY plan_group, version_no DESC
                """, owner, scope.batchId());
    }

    private void requireCatalogView(Scope scope, Map<String, Object> catalog) {
        db.requireOperation(scope, "MASTER".equals(catalog.get("education_level"))
                ? Operation.MASTER_VIEW : Operation.DOCTOR_VIEW);
    }

    public Map<String, Object> activePlan(Scope scope, long catalogId, String group) {
        return db.one("""
                SELECT * FROM m4_actual_plan WHERE catalog_entry_id = ? AND batch_code = ?
                    AND plan_group = ? ORDER BY version_no DESC LIMIT 1
                """, owner(scope, catalogId), scope.batchId(), group)
                .orElseThrow(() -> conflict("缺少实际计划，目录拟招人数不能用于录取评定"));
    }

    public long createPlan(Scope scope, Plan input) {
        requiredText(input.planGroup(), 64, "计划类别");
        requiredText(input.sourceRef(), 255, "实际计划依据");
        return db.change(scope, () -> {
            var catalog = catalog(scope, input.catalogEntryId());
            if ("MASTER".equals(catalog.get("education_level")) && !"MASTER".equals(input.planGroup())) {
                throw invalid("同一硕士目录和批次的三类选拔共用 MASTER 实际计划");
            }
            var owner = owner(scope, input.catalogEntryId());
            var next = number(db.required("""
                    SELECT COALESCE(MAX(version_no), 0) + 1 AS next_version FROM m4_actual_plan
                    WHERE catalog_entry_id = ? AND batch_code = ? AND plan_group = ?
                    """, owner, scope.batchId(), input.planGroup()), "next_version");
            return db.insert("""
                    INSERT INTO m4_actual_plan (catalog_entry_id, batch_code, plan_group, version_no, capacity, source_ref)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, owner, scope.batchId(), input.planGroup(), next, input.capacity(), input.sourceRef());
        });
    }

    public long owner(Scope scope, long catalogId) {
        var catalog = catalog(scope, catalogId);
        var value = catalog.get("quota_owner_entry_id");
        return value == null ? catalogId : ((Number) value).longValue();
    }

    static String cLevel(Level level) {
        return level == Level.MASTER ? "MASTER" : "DOCTOR";
    }
}
