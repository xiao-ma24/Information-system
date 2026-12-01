package com.group13.postgraduate.modules.m4.service.impl;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.*;

import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class M4HandoffService {
    public record Exclusion(long recordId, String candidateName, String reason) {}
    public record Preview(Map<String, Object> batch, List<Map<String, Object>> members, List<Exclusion> exclusions) {}
    public record Download(String fileName, String base64) {}
    private record Member(long recordId, long admissionId, long verificationId,
            String name, String major, String notice, String code) {}

    private final M4WorkflowStore db;
    private final M4OfficialEntryService entries;

    public M4HandoffService(M4WorkflowStore db, M4OfficialEntryService entries) {
        this.db = db;
        this.entries = entries;
    }

    public List<Map<String, Object>> list(Scope scope) {
        return db.rows("""
                SELECT handoff_id, handoff_status, created_at, frozen_at, downloaded_at
                FROM m4_handoff_batch WHERE unit_id = ? AND batch_code = ? ORDER BY handoff_id DESC
                """, scope.unitId(), scope.batchId());
    }

    public void recordOnlineCode(Scope scope, long recordId, String code) {
        if (!validCode(code)) throw invalid("网上报到登录码须为 1 位大写字母加 5 位数字");
        try {
            db.change(scope, () -> {
                var current = entries.current(scope, recordId);
                String old = onlineCode(recordId);
                if (code.equals(old)) return null;
                db.update("""
                        INSERT INTO m4_online_checkin_code (record_id, online_code)
                        VALUES (?, ?) ON DUPLICATE KEY UPDATE
                        online_code = IF(m4_online_checkin_code.record_id = ?, ?, m4_online_checkin_code.online_code)
                        """, recordId, code, recordId, code);
                if (!code.equals(onlineCode(recordId))) {
                    throw conflict("该网上报到登录码已分配给另一条录取事项");
                }
                if ("PASSED".equals(current.get("preliminary_result"))) {
                    invalidateScope(db, scope);
                }
                return null;
            });
        } catch (DuplicateKeyException error) {
            throw conflict("该网上报到登录码已分配给另一条录取事项");
        }
    }

    public Preview create(Scope scope) {
        return db.change(scope, () -> {
            var exclusions = new ArrayList<Exclusion>();
            var members = candidates(scope, exclusions);
            if (members.isEmpty()) return new Preview(null, List.of(), exclusions);
            var id = db.insert("""
                    INSERT INTO m4_handoff_batch (unit_id, batch_code, handoff_status, created_by)
                    VALUES (?, ?, 'PREVIEW', ?)
                    """, scope.unitId(), scope.batchId(), scope.actorId());
            for (var member : members) {
                db.update("""
                        INSERT INTO m4_handoff_member (handoff_id, record_id, admission_id, verification_id,
                            candidate_name, admission_major, notice_no, online_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """, id, member.recordId(), member.admissionId(), member.verificationId(),
                        member.name(), member.major(), member.notice(), member.code());
            }
            action(db, scope, id, "PREVIEW");
            return new Preview(batch(scope, id), details(scope, id), exclusions);
        });
    }

    public List<Map<String, Object>> details(Scope scope, long batchId) {
        batch(scope, batchId);
        return db.rows("""
                SELECT notice_no, candidate_name, admission_major, online_code FROM m4_handoff_member
                WHERE handoff_id = ? AND online_code IS NOT NULL ORDER BY record_id
                """, batchId);
    }

    public Map<String, Object> freeze(Scope scope, long batchId) {
        var result = db.change(scope, () -> {
            var batch = batch(scope, batchId);
            if (!"PREVIEW".equals(batch.get("handoff_status")) && !"FROZEN".equals(batch.get("handoff_status"))) {
                throw conflict("该移交批次无法复核冻结");
            }
            if (!isCurrent(scope, batch)) return null;
            if ("FROZEN".equals(batch.get("handoff_status"))) return batch;
            db.update("""
                    UPDATE m4_handoff_batch SET handoff_status = 'FROZEN', frozen_at = COALESCE(frozen_at, CURRENT_TIMESTAMP)
                    WHERE handoff_id = ?
                    """, batchId);
            action(db, scope, batchId, "FREEZE");
            return batch(scope, batchId);
        });
        return requireFresh(result);
    }

    public void voidBatch(Scope scope, long batchId) {
        db.change(scope, () -> {
            var item = batch(scope, batchId);
            if (!List.of("PREVIEW", "FROZEN").contains(string(item, "handoff_status"))) return null;
            db.update("UPDATE m4_handoff_batch SET handoff_status = ? WHERE handoff_id = ?",
                    item.get("downloaded_at") == null ? "VOID" : "NEEDS_CORRECTION", batchId);
            action(db, scope, batchId, "VOID");
            return null;
        });
    }

    public Download download(Scope scope, long batchId) {
        var result = db.change(scope, () -> {
            var batch = batch(scope, batchId);
            if (!"FROZEN".equals(batch.get("handoff_status"))) throw conflict("名单经复核冻结后才能下载");
            if (!isCurrent(scope, batch)) return null;
            var rows = details(scope, batchId).stream()
                    .map(member -> new HandoffWorkbook.Row(string(member, "notice_no"), string(member, "candidate_name"),
                            string(member, "admission_major"), string(member, "online_code")))
                    .toList();
            var file = HandoffWorkbook.create(rows);
            db.update("UPDATE m4_handoff_batch SET downloaded_at = CURRENT_TIMESTAMP WHERE handoff_id = ?", batchId);
            action(db, scope, batchId, "DOWNLOAD");
            return new Download("新生移交名单-" + batchId + ".xlsx", Base64.getEncoder().encodeToString(file));
        });
        return requireFresh(result);
    }

    private boolean isCurrent(Scope scope, Map<String, Object> batch) {
        long batchId = id(batch, "handoff_id");
        var current = candidates(scope, new ArrayList<>());
        var saved = db.rows("""
                SELECT record_id, admission_id, verification_id, candidate_name, admission_major, notice_no, online_code
                FROM m4_handoff_member WHERE handoff_id = ? ORDER BY record_id
                """, batchId).stream().map(row -> new Member(id(row, "record_id"), id(row, "admission_id"),
                id(row, "verification_id"), string(row, "candidate_name"), string(row, "admission_major"), string(row, "notice_no"),
                string(row, "online_code"))).toList();
        if (current.equals(saved)) return true;
        invalidate(db, scope, batch);
        return false;
    }

    public List<Map<String, Object>> history(Scope scope, long handoffId) {
        batch(scope, handoffId);
        return db.rows("""
                SELECT action_code, actor_id, acted_at FROM m4_handoff_action
                WHERE handoff_id = ? ORDER BY action_id DESC
                """, handoffId);
    }

    static void invalidateScope(M4WorkflowStore db, Scope scope) {
        for (var batch : db.rows("""
                SELECT handoff_id, downloaded_at FROM m4_handoff_batch
                WHERE unit_id = ? AND batch_code = ? AND handoff_status IN ('PREVIEW', 'FROZEN')
                """, scope.unitId(), scope.batchId())) {
            invalidate(db, scope, batch);
        }
    }

    private static void invalidate(M4WorkflowStore db, Scope scope, Map<String, Object> batch) {
        long batchId = id(batch, "handoff_id");
        db.update("UPDATE m4_handoff_batch SET handoff_status = ? WHERE handoff_id = ?",
                batch.get("downloaded_at") == null ? "VOID" : "NEEDS_CORRECTION", batchId);
        action(db, scope, batchId, "SOURCE_CHANGED");
    }

    private static void action(M4WorkflowStore db, Scope scope, long handoffId, String code) {
        db.update("INSERT INTO m4_handoff_action (handoff_id, action_code, actor_id) VALUES (?, ?, ?)",
                handoffId, code, scope.actorId());
    }

    private List<Member> candidates(Scope scope, List<Exclusion> excluded) {
        var included = new ArrayList<Member>();
        for (var row : entries.current(scope)) {
            var outputNotice = string(row, "admission_notice_no");
            String reason = switch (string(row, "confirmation_status")) {
                case "CONFIRMED" -> {
                    if (!"ARRIVED".equals(row.get("arrival_status"))) yield "尚未登记报到";
                    if (!"PASSED".equals(row.get("preliminary_result")) || !"MATCHED".equals(row.get("identity_check_result"))
                            || !"MATCHED".equals(row.get("notice_check_result"))) yield "入学资格初审尚未通过";
                    yield outputNotice == null || outputNotice.isBlank() ? "缺少录取通知书编号" : null;
                }
                default -> "录取结果已撤销";
            };
            long recordId = id(row, "record_id");
            String name = string(row, "candidate_name");
            if (reason != null) {
                excluded.add(new Exclusion(recordId, name, reason));
                continue;
            }
            String major = string(row, "admission_major");
            if (major == null || major.isBlank()) throw conflict(name + "缺少录取专业，请核对正式录取记录");
            String code = onlineCode(recordId);
            if (!validCode(code)) throw conflict(name + "缺少有效的网上报到登录码，请先登记");
            included.add(new Member(recordId, id(row, "admission_id"), id(row, "verification_id"),
                    name, major, outputNotice, code));
        }
        return included;
    }

    private Map<String, Object> batch(Scope scope, long batchId) {
        return db.required("""
                SELECT handoff_id, handoff_status, created_at, frozen_at, downloaded_at
                FROM m4_handoff_batch WHERE unit_id = ? AND batch_code = ? AND handoff_id = ?
                """, scope.unitId(), scope.batchId(), batchId);
    }

    private String onlineCode(long recordId) {
        return db.one("SELECT online_code FROM m4_online_checkin_code WHERE record_id = ?", recordId)
                .map(row -> string(row, "online_code")).orElse(null);
    }

    private static <T> T requireFresh(T result) {
        if (result == null) throw conflict("录取或初审记录已变化，请重新生成移交名单");
        return result;
    }

    private static boolean validCode(String code) {
        return code != null && code.matches("[A-Z][0-9]{5}");
    }
}
