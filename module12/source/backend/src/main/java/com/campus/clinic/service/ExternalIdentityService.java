package com.campus.clinic.service;

import com.campus.clinic.db.Db;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * 跨组身份字段对齐：本组只读引用 student_status_mgmt / faculty_mgmt 两个库。
 * 外部库不允许 team12 写入；这里只在患者建档时按用户填写的学号/工号保存外部主键，
 * 不复制、不同步外部人员数据。
 */
@Service
public class ExternalIdentityService {

    private final Db db;

    public ExternalIdentityService(Db db) {
        this.db = db;
    }

    public Map<String, Object> lookup(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase();
        if (code.matches("^B\\d{6,17}$")) {
            return db.one("SELECT student_id AS external_id, student_name AS name, 'student' AS external_type "
                + "FROM student_status_mgmt.student WHERE student_id=?", code);
        }
        if (code.matches("^E\\d{6,9}$")) {
            return db.one("SELECT emp_id AS external_id, emp_name AS name, 'employee' AS external_type "
                + "FROM faculty_mgmt.t_employee WHERE emp_id=?", code);
        }
        return null;
    }

    /**
     * 新患者建档时按学号/工号回填外部主键，建立可校验的跨库引用。
     */
    public void linkPatient(String patientId, String rawCode) {
        Map<String, Object> identity = lookup(rawCode);
        if (identity == null) {
            return;
        }
        String externalId = Objects.toString(identity.get("external_id"), "");
        String type = Objects.toString(identity.get("external_type"), "");
        if (externalId.isEmpty()) {
            return;
        }
        if ("student".equals(type)) {
            if (db.one("SELECT id FROM hos_patient WHERE student_id=? AND id<>?", externalId, patientId) != null) {
                return;
            }
            db.run("UPDATE hos_patient SET student_id=?, emp_id=NULL, external_source='student_status_mgmt.student' "
                + "WHERE id=?", externalId, patientId);
        } else if ("employee".equals(type)) {
            if (db.one("SELECT id FROM hos_patient WHERE emp_id=? AND id<>?", externalId, patientId) != null) {
                return;
            }
            db.run("UPDATE hos_patient SET emp_id=?, student_id=NULL, external_source='faculty_mgmt.t_employee' "
                + "WHERE id=?", externalId, patientId);
        }
    }
}
