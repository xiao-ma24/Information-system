package cn.faculty;

import static cn.faculty.Core.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/employees/{empId}/appointments")
class Appointments {
    private final Core db;
    Appointments(Core db) { this.db = db; }
    record Appointment(String position, String approvalRef, LocalDate validFrom, LocalDate validTo) {}
    record Revocation(String reason) {}

    @GetMapping
    List<Map<String,Object>> list(Authentication auth,@PathVariable String empId) {
        var p=db.employee(empId,false);
        db.access(auth.getName()).need(empId,string(p,"org_id"),"SELF","HR","COLLEG","LEAD");
        return db.rows("SELECT * FROM t_appointment WHERE emp_id=? ORDER BY appointment_id DESC",empId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Map<String,Object> create(Authentication auth,@PathVariable String empId,@RequestBody Appointment form) {
        var p=db.employee(empId,true);
        db.access(auth.getName()).need(empId,string(p,"org_id"),"HR");
        require("TEACHER".equals(db.assessmentFamily(string(p,"post_type"))),"仅教师岗位可登记双肩挑行政任职依据。");
        String position=required(form.position(),2,80,"行政任职名称");
        String ref=required(form.approvalRef(),3,120,"任职批准依据");
        require(form.validFrom()!=null && form.validTo()!=null && !form.validTo().isBefore(form.validFrom()),"请填写有效的任职起止日期。");
        state(db.count("SELECT COUNT(*) FROM t_appointment WHERE emp_id=? AND revoked_at IS NULL AND approval_ref=? AND valid_from=? AND valid_to=?",
            empId,ref,form.validFrom(),form.validTo())==0,"此任职依据已登记。");
        long id=db.insert("INSERT INTO t_appointment(emp_id,position_name,approval_ref,valid_from,valid_to,recorded_by) VALUES (?,?,?,?,?,?)",
            empId,position,ref,form.validFrom(),form.validTo(),auth.getName());
        db.audit(auth.getName(),"REGISTER_APPOINTMENT","EMPLOYEE",empId,db.map("appointment_id",id,"basis",form));
        return db.one("SELECT * FROM t_appointment WHERE appointment_id=?",id);
    }

    @PostMapping("/{id}/revoke")
    @Transactional
    Map<String,Object> revoke(Authentication auth,@PathVariable String empId,@PathVariable long id,@RequestBody Revocation form) {
        var p=db.employee(empId,true);
        db.access(auth.getName()).need(empId,string(p,"org_id"),"HR");
        String reason=required(form.reason(),3,250,"撤销原因");
        var before=db.one("SELECT * FROM t_appointment WHERE appointment_id=? AND emp_id=? FOR UPDATE",id,empId);
        state(before.get("revoked_at")==null,"该任职依据已撤销。");
        db.sql.update("UPDATE t_appointment SET revoked_at=?,revoked_by=?,revoke_reason=? WHERE appointment_id=?",db.now(),auth.getName(),reason,id);
        db.audit(auth.getName(),"REVOKE_APPOINTMENT","EMPLOYEE",empId,db.map("before",before,"reason",reason));
        return db.one("SELECT * FROM t_appointment WHERE appointment_id=?",id);
    }
}
