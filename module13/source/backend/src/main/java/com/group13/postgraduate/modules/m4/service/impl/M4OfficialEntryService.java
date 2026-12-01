package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;
import static com.group13.postgraduate.modules.m4.service.impl.M4NominationLookup.flag;

import com.group13.postgraduate.modules.m4.model.dto.M4EntryRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.time.temporal.ChronoUnit;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class M4OfficialEntryService {
    private static final String COURSE_ADMISSIONS = "COURSE_MOCK_ADMISSIONS";
    private static final String CURRENT = """
            SELECT o.record_id, o.nomination_level, o.candidate_id, a.admission_id, a.admission_year,
              a.source_admission_no, a.list_batch_no, a.list_version, a.candidate_name, c.major_name AS admission_major,
              a.admission_notice_no,
              a.master_nomination_id, a.doctoral_nomination_id, a.confirmation_status, a.source_ref, a.confirmation_id, a.confirmed_at,
              v.verification_id, COALESCE(v.verification_version, 0) AS verification_version,
              v.arrival_status, v.reported_at, v.identity_check_result, v.notice_check_result,
              v.preliminary_result, v.review_note, v.check_ref, v.reviewer_id, v.reviewed_at
            FROM m4_official_record o
            JOIN confirmed_admission a ON a.admission_id = o.current_admission_id
            LEFT JOIN master_nomination mn ON mn.nomination_id = a.master_nomination_id
            LEFT JOIN doctoral_nomination dn ON dn.nomination_id = a.doctoral_nomination_id
            LEFT JOIN annual_admission_reference r ON r.reference_id = COALESCE(mn.reference_id, dn.reference_id)
            LEFT JOIN admission_catalog_entry c ON c.catalog_entry_id = r.catalog_entry_id
            LEFT JOIN entry_verification v ON v.admission_id = a.admission_id
                AND v.verification_version = (SELECT MAX(prior.verification_version)
                    FROM entry_verification prior WHERE prior.admission_id = a.admission_id)
            WHERE o.unit_id = ? AND o.batch_code = ?
            """;
    private final M4WorkflowStore db;
    private final M4NominationLookup nominations;

    public M4OfficialEntryService(M4WorkflowStore db, M4NominationLookup nominations) {
        this.db = db;
        this.nominations = nominations;
    }

    public List<Map<String, Object>> current(Scope scope) {
        return db.rows(CURRENT + " ORDER BY o.record_id", scope.unitId(), scope.batchId());
    }

    public Map<String, Object> current(Scope scope, long recordId) {
        return db.required(CURRENT + " AND o.record_id = ?", scope.unitId(), scope.batchId(), recordId);
    }

    public record EntryHistory(List<Map<String, Object>> admissions, List<Map<String, Object>> verifications) {}

    public EntryHistory history(Scope scope, long recordId) {
        var item = current(scope, recordId);
        var admissions = db.rows("""
                SELECT admission_id, list_batch_no, list_version, candidate_name, admission_notice_no,
                    confirmation_status, confirmed_at, source_ref
                FROM confirmed_admission WHERE admission_year = ? AND source_system = ? AND source_admission_no = ?
                ORDER BY list_version DESC
                """, number(item, "admission_year"), COURSE_ADMISSIONS, string(item, "source_admission_no"));
        var verifications = db.rows("""
                SELECT v.*, a.list_version FROM entry_verification v
                JOIN confirmed_admission a ON a.admission_id = v.admission_id
                WHERE a.admission_year = ? AND a.source_system = ? AND a.source_admission_no = ?
                ORDER BY a.list_version DESC, v.verification_version DESC
                """, number(item, "admission_year"), COURSE_ADMISSIONS, string(item, "source_admission_no"));
        return new EntryHistory(admissions, verifications);
    }

    public Map<String, Object> accept(Scope scope, OfficialResult input) {
        requiredText(input.sourceAdmissionNo(), 64, "来源录取编号");
        requiredText(input.listBatchNo(), 64, "来源名单批次");
        requiredText(input.candidateName(), 100, "录取姓名");
        requiredText(input.sourceRef(), 255, "来源名单依据");
        var notice = input.noticeNo() == null || input.noticeNo().isEmpty() ? null
                : requiredText(input.noticeNo(), 64, "录取通知书编号");
        try {
            return db.change(scope, () -> importLocked(scope, input, notice));
        } catch (DuplicateKeyException e) {
            throw conflict("该来源编号或考生已有录取事项，请核对名单来源");
        }
    }

    private Map<String, Object> importLocked(Scope scope, OfficialResult input, String notice) {
        var nomination = nominations.find(scope, input.level(), input.nominationId());
        var year = number(nomination, "admission_year");
        var candidate = string(nomination, "candidate_id");
        var stream = db.one("""
                SELECT record_id, source_admission_no, unit_id, batch_code, current_admission_id
                FROM m4_official_record WHERE admission_year = ? AND nomination_level = ? AND candidate_id = ?
                FOR UPDATE
                """, year, input.level().name(), candidate);
        if (stream.isPresent() && (!scope.unitId().equals(string(stream.get(), "unit_id"))
                || !scope.batchId().equals(string(stream.get(), "batch_code"))
                || !input.sourceAdmissionNo().equals(string(stream.get(), "source_admission_no")))) {
            throw conflict("同一考生已有不同归属或来源编号的录取事项，请先核对来源");
        }

        var previous = stream.isEmpty() ? null : current(scope, id(stream.get(), "record_id"));
        if (previous != null && input.version() <= number(previous, "list_version")) {
            if (matchesCurrent(previous, input, notice)) return previous;
            throw conflict("来源版本已经使用或早于现行版本，请核对正式名单");
        }
        if (input.status() == Confirmation.REVOKED && previous == null) {
            throw conflict("找不到要撤销的正式录取事项");
        }

        Long confirmation = null;
        if (input.status() == Confirmation.CONFIRMED) {
            nominations.requireActiveBasis(nomination);
            nominations.requirePrechecked(input.level(), nomination);
            if (!"NOMINATED".equals(nomination.get("decision")) || !"PASSED".equals(nomination.get("review_result"))
                    || nomination.get("publication_ref") == null || !flag(nomination, "upstream_ready")) {
                throw conflict("须先完成拟录取审核、公示和报审依据登记");
            }
            confirmation = nominations.acceptedConfirmation(input.level(), nomination);
            requireAvailable(scope, input.level(), nomination, previous);
        } else if (!Objects.equals(previous.get(nominationColumn(input.level())), input.nominationId())) {
            throw conflict("撤销时须引用当前录取版本所用的评定");
        }

        long recordId = previous != null ? id(previous, "record_id") : db.insert("""
                INSERT INTO m4_official_record (unit_id, batch_code, admission_year, nomination_level,
                    candidate_id, source_system, source_admission_no) VALUES (?, ?, ?, ?, ?, ?, ?)
                """, scope.unitId(), scope.batchId(), year, input.level().name(), candidate, COURSE_ADMISSIONS,
                input.sourceAdmissionNo());

        long admissionId = db.insert("""
                INSERT INTO confirmed_admission (admission_year, source_system, source_admission_no,
                    list_batch_no, list_version, master_nomination_id, doctoral_nomination_id, confirmation_id,
                    candidate_name, admission_notice_no, confirmation_status, confirmed_at, source_ref)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, year, COURSE_ADMISSIONS, input.sourceAdmissionNo(), input.listBatchNo(), input.version(),
                input.level() == Level.MASTER ? input.nominationId() : null,
                input.level() == Level.DOCTOR ? input.nominationId() : null, confirmation, input.candidateName(),
                notice, input.status().name(), input.sourceConfirmedAt().truncatedTo(ChronoUnit.SECONDS), input.sourceRef());
        db.update("UPDATE m4_official_record SET current_admission_id = ? WHERE record_id = ?", admissionId, recordId);
        if (previous != null && "PASSED".equals(previous.get("preliminary_result"))) {
            M4HandoffService.invalidateScope(db, scope);
        }
        return current(scope, recordId);
    }

    private boolean matchesCurrent(Map<String, Object> previous, OfficialResult input, String notice) {
        return input.version() == number(previous, "list_version")
                && Objects.equals(previous.get(nominationColumn(input.level())), input.nominationId())
                && input.listBatchNo().equals(previous.get("list_batch_no"))
                && input.status().name().equals(previous.get("confirmation_status"))
                && input.candidateName().equals(previous.get("candidate_name"))
                && Objects.equals(notice, previous.get("admission_notice_no"))
                && input.sourceRef().equals(previous.get("source_ref"))
                && input.sourceConfirmedAt().truncatedTo(ChronoUnit.SECONDS).equals(time(previous, "confirmed_at"));
    }

    private void requireAvailable(Scope scope, Level level, Map<String, Object> nomination, Map<String, Object> previous) {
        long recordId = previous == null ? 0L : id(previous, "record_id");
        var used = db.required("""
                SELECT COUNT(*) AS used FROM m4_official_record o
                JOIN confirmed_admission a ON a.admission_id = o.current_admission_id
                JOIN m4_nomination_plan np ON np.nomination_level = o.nomination_level
                    AND np.nomination_id = COALESCE(a.master_nomination_id, a.doctoral_nomination_id)
                JOIN m4_actual_plan p ON p.plan_id = np.plan_id
                JOIN admission_catalog_entry c ON c.catalog_entry_id = p.catalog_entry_id
                JOIN admission_catalog_entry requested ON requested.entry_code = c.entry_code
                WHERE o.unit_id = ? AND o.batch_code = ? AND o.nomination_level = ? AND o.record_id <> ?
                    AND a.confirmation_status = 'CONFIRMED' AND requested.catalog_entry_id = ? AND p.plan_group = ?
                """, scope.unitId(), scope.batchId(), level.name(), recordId, id(nomination, "plan_catalog_id"),
                string(nomination, "plan_group"));
        if (number(used, "used") >= number(nomination, "capacity")) {
            throw conflict("该实际计划下没有可用名额，请核对现行录取名单");
        }
    }

    private static String nominationColumn(Level level) {
        return level == Level.MASTER ? "master_nomination_id" : "doctoral_nomination_id";
    }

    public Map<String, Object> arrival(Scope scope, long recordId, Arrival input) {
        return db.change(scope, () -> {
            var item = current(scope, recordId);
            requireCurrentAdmission(item, input.admissionId());
            if ("ARRIVED".equals(item.get("arrival_status"))) return item;
            requireEntryVersion(item, input.expectedVerificationVersion());
            db.insert("""
                    INSERT INTO entry_verification (admission_id, verification_version, arrival_status, reported_at,
                        preliminary_result, reviewer_id, reviewed_at)
                    VALUES (?, ?, 'ARRIVED', CURRENT_TIMESTAMP, 'PENDING', ?, CURRENT_TIMESTAMP)
                    """, input.admissionId(), input.expectedVerificationVersion() + 1, scope.actorId());
            return current(scope, recordId);
        });
    }

    public Map<String, Object> preliminary(Scope scope, long recordId, Preliminary input) {
        var reason = input.reason() == null || input.reason().isBlank() ? null
                : requiredText(input.reason(), 255, "未通过原因");
        requiredText(input.evidence(), 255, "初审依据");
        var passes = input.result() == PreliminaryResult.PASSED;
        if (passes && (!input.identityMatches() || !input.noticeMatches())) {
            throw invalid("身份证件与录取通知书均核验相符后才能通过初审");
        }
        if (!passes && reason == null) throw invalid("初审不通过时须填写原因");
        return db.change(scope, () -> {
            var item = current(scope, recordId);
            requireCurrentAdmission(item, input.admissionId());
            if (!"ARRIVED".equals(item.get("arrival_status"))) throw conflict("登记到校报到后才能办理初审");
            if (passes && (item.get("admission_notice_no") == null || string(item, "admission_notice_no").isBlank())) {
                throw conflict("录取通知书编号缺失，请核对正式名单");
            }
            var identity = input.identityMatches() ? "MATCHED" : "MISMATCHED";
            var notice = input.noticeMatches() ? "MATCHED" : "MISMATCHED";
            if (input.result().name().equals(item.get("preliminary_result")) && identity.equals(item.get("identity_check_result"))
                    && notice.equals(item.get("notice_check_result")) && input.evidence().equals(item.get("check_ref"))
                    && Objects.equals(reason, item.get("review_note"))) return item;
            requireEntryVersion(item, input.expectedVerificationVersion());
            db.insert("""
                    INSERT INTO entry_verification (admission_id, verification_version, arrival_status, reported_at,
                        identity_check_result, notice_check_result, preliminary_result, check_ref,
                        reviewer_id, reviewed_at, review_note)
                    VALUES (?, ?, 'ARRIVED', ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?)
                    """, input.admissionId(), input.expectedVerificationVersion() + 1, time(item, "reported_at"),
                    identity, notice, input.result().name(), input.evidence(), scope.actorId(), reason);
            if (passes || "PASSED".equals(item.get("preliminary_result"))) {
                M4HandoffService.invalidateScope(db, scope);
            }
            return current(scope, recordId);
        });
    }

    private static void requireCurrentAdmission(Map<String, Object> item, long expected) {
        if (id(item, "admission_id") != expected || !"CONFIRMED".equals(item.get("confirmation_status"))) {
            throw conflict("录取名单已更正或撤销，请刷新后核对现行版本");
        }
    }

    private static void requireEntryVersion(Map<String, Object> item, int expected) {
        if (number(item, "verification_version") != expected) {
            throw conflict("报到或初审记录已更新，请刷新后再办理");
        }
    }
}
