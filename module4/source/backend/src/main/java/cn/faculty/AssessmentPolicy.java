package cn.faculty;

import static cn.faculty.Core.*;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class AssessmentPolicy {
    private final Core db;
    AssessmentPolicy(Core db) { this.db = db; }

    String college(String org) {
        var unit = db.one("SELECT org_id,parent_id FROM t_org WHERE org_id=?", org);
        while (unit.get("parent_id") != null) {
            var parent = db.one("SELECT org_id,parent_id FROM t_org WHERE org_id=?", unit.get("parent_id"));
            if (parent.get("parent_id") == null) break;
            unit = parent;
        }
        return string(unit,"org_id");
    }

    Map<String,Object> lock(Map<String,Object> row) {
        return db.one("SELECT * FROM t_assess_quota WHERE assess_year=? AND org_id=? FOR UPDATE",
            row.get("assess_year"),row.get("quota_org_id"));
    }

    void lockBatch(Object batchId) {
        for (var row : db.rows("SELECT DISTINCT assess_year,quota_org_id FROM t_assess_result WHERE batch_id=? ORDER BY assess_year,quota_org_id",batchId)) lock(row);
    }

    boolean stale(Map<String,Object> row) {
        var payload = db.object(row.get("payload"));
        if (!payload.containsKey("trace_ids")) return false;
        return db.count("""
            SELECT COUNT(*) FROM t_trace t JOIN t_snapshot s ON s.snapshot_id=t.snapshot_id
            JOIN JSON_TABLE(?, '$.trace_ids[*]' COLUMNS (id VARCHAR(20) PATH '$')) jt ON jt.id=t.trace_id
            WHERE t.result_id=? AND EXISTS (SELECT 1 FROM t_snapshot n WHERE n.emp_id=s.emp_id
              AND n.source_period=s.source_period AND n.metric_code=s.metric_code AND n.sequence_no>s.sequence_no)
            """, db.encode(payload),row.get("result_id")) > 0;
    }

    void fresh(Map<String,Object> row) {
        state(!stale(row),"来源数据已更正，请人事重新计分并重新核对、评议后再办理。");
    }
}
