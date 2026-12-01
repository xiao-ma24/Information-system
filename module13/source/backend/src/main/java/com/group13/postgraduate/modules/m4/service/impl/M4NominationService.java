package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;
import static com.group13.postgraduate.modules.m4.service.impl.M4NominationLookup.flag;

import com.group13.postgraduate.modules.m4.model.dto.M4NominationRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class M4NominationService {
    private record Basis(long ruleId, long referenceId, Parameters parameters) {}
    record Ranked(long candidateRecordId, long assessmentId, Basis basis, BigDecimal initial,
            BigDecimal assessment, BigDecimal evaluation) {}
    public record RunResult(int candidates, int nominated, int availableSeats) {}

    private final M4WorkflowStore db;
    private final M4RulesService rules;
    private final M4NominationLookup lookup;

    public M4NominationService(M4WorkflowStore db, M4RulesService rules, M4NominationLookup lookup) {
        this.db = db;
        this.rules = rules;
        this.lookup = lookup;
    }

    public RunResult run(Scope scope, Run input) {
        var level = input.category() == Category.DOCTORAL_GENERAL ? Level.DOCTOR : Level.MASTER;
        return db.change(scope, () -> {
            var catalogId = input.catalogEntryId();
            var group = requiredText(input.planGroup(), 64, "计划类别");
            var plan = rules.activePlan(scope, catalogId, group);
            var owner = id(plan, "catalog_entry_id");
            var requestedBasis = basis(scope, catalogId, input.category());
            if (level == Level.MASTER && !"MASTER".equals(group)) throw invalid("请选择 MASTER 实际计划");
            var used = usedSeats(scope, level, owner, group);
            var seats = number(plan, "capacity") - used;
            if (seats < 0) throw conflict("实际计划少于已确认录取人数，请复核现行计划");
            var ranked = candidates(scope, level, owner, input.category(), group, requestedBasis);
            var order = rankingOrder(requestedBasis.parameters().tieBreak());
            ranked.sort(order);
            var count = Math.min(ranked.size(), seats);
            if (count > 0 && count < ranked.size() && order.compare(ranked.get(count - 1), ranked.get(count)) == 0) {
                throw conflict("名额边界存在并列，现行规则无法区分，请补充已确认的处理依据");
            }
            int rank = 0;
            for (int i = 0; i < ranked.size(); i++) {
                if (i == 0 || order.compare(ranked.get(i - 1), ranked.get(i)) != 0) rank = i + 1;
                var row = ranked.get(i);
                var nominationId = writeNomination(scope, level, row, rank, group, i < count);
                db.update("""
                        INSERT INTO m4_nomination_plan (nomination_level, nomination_id, plan_id) VALUES (?, ?, ?)
                        """, level.name(), nominationId, id(plan, "plan_id"));
            }
            return new RunResult(ranked.size(), count, seats);
        });
    }

    private Basis basis(Scope scope, long catalogId, Category category) {
        var rule = rules.activeRule(scope, catalogId, category);
        var ref = rules.publishedReference(scope, catalogId);
        return new Basis(id(rule, "rule_id"), id(ref, "reference_id"), rules.parameters(rule));
    }

    private List<Ranked> candidates(Scope scope, Level level, long owner, Category category, String group,
            Basis selectedBasis) {
        var rows = level == Level.MASTER ? masters(scope, owner, category) : doctors(scope, owner, group);
        var candidates = new ArrayList<Ranked>();
        var byCatalog = new HashMap<Long, Basis>();
        for (var row : rows) {
            if (flag(row, "official_exists")) continue;
            if ("FAILED".equals(row.get("prerequisite"))) continue;
            if (!"PASSED".equals(row.get("prerequisite"))
                    || !flag(row, "attendance_ready") || row.get("assessment_id") == null
                    || !flag(row, "assessment_verified")) {
                throw conflict("评定范围仍有未完成资格、参试确认或考核记录，请先核对名单");
            }
            if (!"QUALIFIED".equals(row.get("assessment_result"))) continue;

            var currentBasis = byCatalog.computeIfAbsent(id(row, "catalog_entry_id"),
                    catalogId -> basis(scope, catalogId, category));
            if (!equivalent(selectedBasis.parameters(), currentBasis.parameters())) {
                throw conflict("共享实际计划下的目录评分规则不一致，须统一同组的评定口径");
            }
            var initial = (BigDecimal) row.get("initial_score");
            var assessment = (BigDecimal) row.get("assessment_score");
            if (assessment == null) throw conflict("合格考核缺少成绩");
            if (assessment.compareTo(currentBasis.parameters().minimumAssessment()) < 0) continue;
            var score = evaluate(currentBasis.parameters(), initial, assessment, category);
            if (level == Level.MASTER) score = score.add(policyBonus(id(row, "assessment_id"), currentBasis.parameters()));
            candidates.add(new Ranked(id(row, "application_id"), id(row, "assessment_id"), currentBasis,
                    initial, assessment, score));
        }
        return candidates;
    }

    private List<Map<String, Object>> masters(Scope scope, long owner, Category category) {
        db.rows("""
                SELECT a.application_id FROM master_retest_application a
                JOIN admission_catalog_entry c ON c.catalog_entry_id = a.catalog_entry_id
                WHERE c.training_unit_code = ? AND a.batch_code = ? AND COALESCE(c.quota_owner_entry_id, c.catalog_entry_id) = ?
                    AND a.selection_category = ? AND a.source_system = 'COURSE_MOCK'
                ORDER BY a.application_id FOR UPDATE
                """, scope.unitId(), scope.batchId(), owner, category.name());
        return db.rows("""
                SELECT a.application_id, a.catalog_entry_id, a.review_status AS prerequisite,
                    (a.selection_category = 'MASTER_FIRST' OR a.retest_confirmed_at IS NOT NULL) AS attendance_ready,
                    s.score_record_id AS assessment_id, s.initial_score, s.retest_score AS assessment_score,
                    s.retest_result AS assessment_result, s.verified_at IS NOT NULL AS assessment_verified,
                    EXISTS (SELECT 1 FROM m4_official_record o JOIN confirmed_admission d ON d.admission_id = o.current_admission_id
                      WHERE o.nomination_level = 'MASTER' AND o.candidate_id = a.candidate_id
                          AND o.admission_year = a.admission_year AND d.confirmation_status = 'CONFIRMED') AS official_exists
                FROM master_retest_application a
                JOIN admission_catalog_entry c ON c.catalog_entry_id = a.catalog_entry_id
                LEFT JOIN master_score_record s ON s.application_id = a.application_id
                    AND s.score_version = (SELECT MAX(v.score_version) FROM master_score_record v WHERE v.application_id = a.application_id)
                WHERE c.training_unit_code = ? AND a.batch_code = ? AND COALESCE(c.quota_owner_entry_id, c.catalog_entry_id) = ?
                    AND a.selection_category = ? AND a.source_system = 'COURSE_MOCK'
                ORDER BY a.application_id
                """, scope.unitId(), scope.batchId(), owner, category.name());
    }

    private List<Map<String, Object>> doctors(Scope scope, long owner, String group) {
        return db.rows("""
                SELECT a.application_id, a.catalog_entry_id,
                    CASE WHEN mr.material_batch_version IS NULL OR mr.material_batch_version <> (SELECT MAX(q.material_batch_version)
                           FROM doctoral_application_material q WHERE q.application_id = a.application_id) THEN 'PENDING'
                         WHEN mr.material_review_result = 'FAILED' OR mr.shortlist_status = 'NOT_SHORTLISTED' THEN 'FAILED'
                         WHEN mr.material_review_result = 'PASSED' AND mr.shortlist_status = 'SHORTLISTED' THEN 'PASSED'
                         ELSE 'PENDING' END AS prerequisite,
                    (mr.material_batch_version = (SELECT MAX(q.material_batch_version)
                        FROM doctoral_application_material q WHERE q.application_id = a.application_id)
                        AND sr.condition_status = 'CONFIRMED') AS attendance_ready,
                    s.assessment_id, NULL AS initial_score, s.assessment_score, s.assessment_result,
                    s.verified_at IS NOT NULL AS assessment_verified,
                    EXISTS (SELECT 1 FROM m4_official_record o JOIN confirmed_admission d ON d.admission_id = o.current_admission_id
                      WHERE o.nomination_level = 'DOCTOR' AND o.candidate_id = a.candidate_id
                          AND o.admission_year = a.admission_year AND d.confirmation_status = 'CONFIRMED') AS official_exists
                FROM doctoral_application a JOIN admission_catalog_entry c ON c.catalog_entry_id = a.catalog_entry_id
                JOIN m4_doctoral_track t ON t.application_id = a.application_id
                LEFT JOIN doctoral_material_review mr ON mr.application_id = a.application_id
                    AND mr.review_version = (SELECT MAX(v.review_version) FROM doctoral_material_review v WHERE v.application_id = a.application_id)
                LEFT JOIN doctoral_screening_rule sr ON sr.screening_rule_id = mr.screening_rule_id
                LEFT JOIN doctoral_assessment s ON s.review_id = mr.review_id
                    AND s.assessment_version = (SELECT MAX(v.assessment_version) FROM doctoral_assessment v WHERE v.review_id = mr.review_id)
                WHERE c.training_unit_code = ? AND a.batch_code = ? AND COALESCE(c.quota_owner_entry_id, c.catalog_entry_id) = ?
                    AND t.plan_group = ? AND a.source_system = 'COURSE_MOCK'
                ORDER BY a.application_id
                """, scope.unitId(), scope.batchId(), owner, group);
    }

    private int usedSeats(Scope scope, Level level, long owner, String group) {
        return number(db.required("""
                SELECT COUNT(*) AS used FROM m4_official_record o
                JOIN confirmed_admission d ON d.admission_id = o.current_admission_id
                JOIN m4_nomination_plan np ON np.nomination_level = o.nomination_level
                    AND np.nomination_id = COALESCE(d.master_nomination_id, d.doctoral_nomination_id)
                JOIN m4_actual_plan ap ON ap.plan_id = np.plan_id
                JOIN admission_catalog_entry previous ON previous.catalog_entry_id = ap.catalog_entry_id
                JOIN admission_catalog_entry current_catalog ON current_catalog.entry_code = previous.entry_code
                WHERE d.confirmation_status = 'CONFIRMED' AND o.unit_id = ? AND o.batch_code = ?
                    AND o.nomination_level = ? AND current_catalog.catalog_entry_id = ? AND ap.plan_group = ?
                """, scope.unitId(), scope.batchId(), level.name(), owner, group), "used");
    }

    private long writeNomination(Scope scope, Level level, Ranked row, int rank, String group, boolean selected) {
        String result = selected ? "NOMINATED" : "NOT_SELECTED";
        if (level == Level.MASTER) {
            int next = number(db.required("""
                    SELECT COALESCE(MAX(evaluation_version), 0) + 1 AS next_version FROM master_nomination WHERE application_id = ?
                    """, row.candidateRecordId()), "next_version");
            return db.insert("""
                    INSERT INTO master_nomination (application_id, evaluation_version, score_record_id, rule_id,
                        reference_id, evaluation_score, ranking_group, rank_no, decision, decided_by, decided_at, review_result)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, 'PENDING')
                    """, row.candidateRecordId(), next, row.assessmentId(), row.basis().ruleId(), row.basis().referenceId(),
                    row.evaluation(), group, rank, result, scope.actorId());
        }
        int next = number(db.required("""
                SELECT COALESCE(MAX(n.evaluation_version), 0) + 1 AS next_version FROM doctoral_nomination n
                JOIN doctoral_assessment a ON a.assessment_id = n.assessment_id
                JOIN doctoral_material_review r ON r.review_id = a.review_id WHERE r.application_id = ?
                """, row.candidateRecordId()), "next_version");
        return db.insert("""
                INSERT INTO doctoral_nomination (assessment_id, evaluation_version, rule_id, reference_id, evaluation_score,
                    ranking_group, rank_no, decision, decided_by, decided_at, review_result)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, 'PENDING')
                """, row.assessmentId(), next, row.basis().ruleId(), row.basis().referenceId(),
                row.evaluation(), group, rank, result, scope.actorId());
    }

    public List<Map<String, Object>> decisions(Scope scope, Level level, long nominationId) {
        lookup.find(scope, level, nominationId);
        return db.rows("""
                SELECT action_code, source_ref, actor_id, acted_at FROM m4_nomination_evidence
                WHERE nomination_level = ? AND nomination_id = ?
                ORDER BY acted_at, FIELD(action_code, 'PRECHECK', 'APPROVE', 'RETURN', 'PUBLISH', 'UPSTREAM_REVIEW')
                """, level.name(), nominationId);
    }

    public Map<String, Object> recordDecision(Scope scope, Level level, long nominationId, Action input) {
        requiredText(input.sourceRef(), 255, "办理依据");
        return db.change(scope, () -> {
            var item = lookup.find(scope, level, nominationId);
            var operation = switch (input.decision()) {
                case PRECHECK -> Operation.NOMINATION_PRECHECK;
                case APPROVE -> Operation.NOMINATION_REVIEW;
                case RETURN -> M4NominationLookup.flag(item, "prechecked")
                        ? Operation.NOMINATION_REVIEW : Operation.NOMINATION_PRECHECK;
                case PUBLISH -> Operation.NOMINATION_PUBLISH;
                case UPSTREAM_REVIEW -> Operation.NOMINATION_UPSTREAM;
            };
            db.requireOperation(scope, operation);
            var previous = db.one("""
                    SELECT source_ref FROM m4_nomination_evidence WHERE nomination_level = ?
                        AND nomination_id = ? AND action_code = ?
                    """, level.name(), nominationId, input.decision().name());
            if (previous.isPresent()) {
                if (input.sourceRef().equals(previous.get().get("source_ref"))) return item;
                throw conflict("该环节已有不同办理依据，请核对后重新评定");
            }
            lookup.requireActiveBasis(item);
            if (!"NOMINATED".equals(item.get("decision"))) throw conflict("该记录未进入拟录取名单");
            String table = level == Level.MASTER ? "master_nomination" : "doctoral_nomination";
            switch (input.decision()) {
                case PRECHECK -> {
                    // Older classroom reviews can attach their missing source evidence.
                    if (!List.of("PENDING", "PASSED").contains(item.get("review_result"))) {
                        throw conflict("当前评定不能登记审核依据");
                    }
                    lookup.acceptedConfirmation(level, item);
                }
                case APPROVE, RETURN -> {
                    if (!"PENDING".equals(item.get("review_result"))) throw conflict("拟录取已处理");
                    if (input.decision() == Decision.APPROVE) {
                        lookup.requirePrechecked(level, item);
                        lookup.acceptedConfirmation(level, item);
                    }
                    db.update("UPDATE " + table + " SET review_result = ?, reviewed_at = CURRENT_TIMESTAMP WHERE nomination_id = ?",
                            input.decision() == Decision.APPROVE ? "PASSED" : "RETURNED", nominationId);
                }
                case PUBLISH, UPSTREAM_REVIEW -> {
                    if (!"PASSED".equals(item.get("review_result"))) throw conflict("审核通过后才能登记公示和报审");
                    lookup.requirePrechecked(level, item);
                    lookup.acceptedConfirmation(level, item);
                    if (input.decision() == Decision.PUBLISH) {
                        db.update("UPDATE " + table + " SET publication_ref = ? WHERE nomination_id = ?", input.sourceRef(), nominationId);
                    } else if (item.get("publication_ref") == null) {
                        throw conflict("登记公示依据后才能登记报审");
                    }
                }
            }
            db.update("""
                    INSERT INTO m4_nomination_evidence (nomination_level, nomination_id, action_code, source_ref, actor_id)
                    VALUES (?, ?, ?, ?, ?)
                    """, level.name(), nominationId, input.decision().name(), input.sourceRef(), scope.actorId());
            return lookup.find(scope, level, nominationId);
        });
    }

    public List<Map<String, Object>> confirmations(Scope scope, long nominationId) {
        var item = lookup.find(scope, Level.MASTER, nominationId);
        M4NominationLookup.confirmationSource(string(item, "selection_category"));
        return db.rows("""
                SELECT * FROM master_pending_admission_confirmation WHERE nomination_id = ?
                ORDER BY sent_at DESC, confirmation_id DESC
                """, nominationId);
    }

    public void receiveConfirmation(Scope scope, long nominationId, Confirmation input) {
        requiredText(input.noticeNo(), 64, "来源通知编号");
        requiredText(input.sourceRef(), 255, "服务系统依据");
        if (input.deadline() != null && input.deadline().isBefore(input.sentAt())
                || input.respondedAt() != null && input.respondedAt().isBefore(input.sentAt())
                || (input.response() == Response.PENDING && input.respondedAt() != null)
                || (input.response() == Response.ACCEPTED || input.response() == Response.REFUSED) && input.respondedAt() == null
                || input.response() == Response.ACCEPTED && input.deadline() != null && input.respondedAt().isAfter(input.deadline())) {
            throw invalid("通知发出、截止及响应时间不符合确认顺序");
        }
        db.change(scope, () -> {
            var item = lookup.find(scope, Level.MASTER, nominationId);
            lookup.requireActiveBasis(item);
            if (!"NOMINATED".equals(item.get("decision"))) throw conflict("该记录未进入拟录取名单");
            var source = M4NominationLookup.confirmationSource(string(item, "selection_category"));
            var previous = db.one("""
                    SELECT * FROM master_pending_admission_confirmation WHERE source_system = ? AND external_notice_no = ?
                    """, source, input.noticeNo());
            if (previous.isEmpty()) {
                db.update("""
                        INSERT INTO master_pending_admission_confirmation (nomination_id, source_system, external_notice_no,
                            sent_at, confirm_deadline, response_status, responded_at, source_ref) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """, nominationId, source, input.noticeNo(), input.sentAt(), input.deadline(), input.response().name(),
                        input.respondedAt(), input.sourceRef());
            } else {
                var old = previous.get();
                if (id(old, "nomination_id") != nominationId || !input.sentAt().equals(time(old, "sent_at"))
                        || !Objects.equals(input.deadline(), time(old, "confirm_deadline"))) {
                    throw conflict("同一来源通知编号的归属或时间不一致");
                }
                if (input.response().name().equals(old.get("response_status"))
                        && Objects.equals(input.respondedAt(), time(old, "responded_at")) && input.sourceRef().equals(old.get("source_ref"))) {
                    return null;
                }
                if (!"PENDING".equals(old.get("response_status")) && input.response() != Response.REVOKED) {
                    throw conflict("确认结论已登记，请核对服务系统的新通知或撤销依据");
                }
                db.update("""
                        UPDATE master_pending_admission_confirmation SET response_status = ?, responded_at = ?, source_ref = ?
                        WHERE confirmation_id = ?
                        """, input.response().name(), input.respondedAt(), input.sourceRef(), id(old, "confirmation_id"));
            }
            return null;
        });
    }

    static BigDecimal evaluate(Parameters rule, BigDecimal initial, BigDecimal assessment, Category category) {
        boolean requiresInitial = category == Category.MASTER_FIRST || category == Category.MASTER_TRANSFER;
        if (assessment.signum() < 0 || assessment.compareTo(rule.maxAssessment()) > 0
                || requiresInitial && (initial == null || initial.signum() < 0 || initial.compareTo(rule.maxInitial()) > 0)) {
            throw conflict("成绩超出已批准规则的区间或缺少必填成绩");
        }
        var fraction = assessment.divide(rule.maxAssessment(), MathContext.DECIMAL128)
                .multiply(BigDecimal.ONE.subtract(rule.initialWeight()));
        if (requiresInitial) fraction = fraction.add(initial.divide(rule.maxInitial(), MathContext.DECIMAL128)
                .multiply(rule.initialWeight()));
        return fraction.multiply(new BigDecimal("100")).setScale(4, RoundingMode.HALF_UP);
    }

    private static Comparator<Ranked> rankingOrder(TieBreak tieBreak) {
        var order = Comparator.comparing(Ranked::evaluation, Comparator.reverseOrder());
        return switch (tieBreak) {
            case RETEST -> order.thenComparing(Ranked::assessment, Comparator.reverseOrder());
            case INITIAL -> order.thenComparing(Ranked::initial, Comparator.reverseOrder());
            case NONE -> order;
        };
    }

    private BigDecimal policyBonus(long scoreId, Parameters rule) {
        var total = BigDecimal.ZERO;
        for (var item : db.rows("""
                SELECT component_code, score, source_ref, verification_status FROM master_score_component
                WHERE score_record_id = ? AND component_type = 'POLICY_BONUS'
                """, scoreId)) {
            var points = (BigDecimal) item.get("score");
            if (!rule.bonusCodes().contains(string(item, "component_code"))
                    || !"VERIFIED".equals(item.get("verification_status")) || item.get("source_ref") == null
                    || points == null || points.signum() <= 0) {
                throw conflict("加分项缺少核验依据或超出已批准的适用范围");
            }
            total = total.add(points);
        }
        if (total.compareTo(rule.bonusLimit()) > 0) throw conflict("政策加分超过现行规则上限");
        return total;
    }

    private static boolean equivalent(Parameters left, Parameters right) {
        return left.tieBreak() == right.tieBreak() && left.initialWeight().compareTo(right.initialWeight()) == 0
                && left.maxAssessment().compareTo(right.maxAssessment()) == 0
                && left.minimumAssessment().compareTo(right.minimumAssessment()) == 0
                && left.bonusLimit().compareTo(right.bonusLimit()) == 0 && left.bonusCodes().equals(right.bonusCodes())
                && (left.maxInitial() == right.maxInitial() || left.maxInitial() != null && right.maxInitial() != null
                    && left.maxInitial().compareTo(right.maxInitial()) == 0);
    }
}
