package com.ustb.logistics.module.auth;

import com.ustb.logistics.common.ApiResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final JdbcTemplate jdbc;
    private final CurrentUserService currentUserService;

    public AuthController(JdbcTemplate jdbc, CurrentUserService currentUserService) {
        this.jdbc = jdbc;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/me")
    public ApiResult<CurrentUser> me() {
        return ApiResult.ok(currentUserService.current());
    }

    /**
     * 个人中心：当前用户的基本信息 + 与他相关的数据条数。
     * 不返回角色能力说明（那属于产品文案，不放接口里）。
     */
    @GetMapping("/profile")
    public ApiResult<Map<String, Object>> profile() {
        CurrentUser user = currentUserService.current();

        Map<String, Object> person = jdbc.queryForMap("""
                SELECT person_id, person_code, name, gender, phone, department,
                       position, employment_type, hire_date, person_category
                  FROM lg_person
                 WHERE person_id = ?
                """, user.personId());

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("myRepairCount", countOne(
                "SELECT COUNT(*) FROM lg_repair_order WHERE reporter_id = ?", user.personId()));
        stats.put("handledCount", countOne(
                "SELECT COUNT(*) FROM lg_repair_order WHERE handler_id = ?", user.personId()));
        stats.put("handledDoneCount", countOne(
                "SELECT COUNT(*) FROM lg_repair_order WHERE handler_id = ? AND repair_status = 2", user.personId()));
        stats.put("myRequisitionCount", countOne(
                "SELECT COUNT(*) FROM lg_requisition WHERE applicant_id = ?", user.personId()));
        stats.put("myScheduleCount", countOne(
                "SELECT COUNT(*) FROM lg_schedule WHERE person_id = ?", user.personId()));
        stats.put("myDormApplyCount", countOne(
                "SELECT COUNT(*) FROM lg_dorm_apply WHERE applicant_id = ?", user.personId()));
        stats.put("myUnpaidBillCount", countOne(
                "SELECT COUNT(*) FROM lg_charge_bill WHERE person_id = ? AND charge_status IN (0, 1)", user.personId()));
        stats.put("myComplaintCount", countOne(
                "SELECT COUNT(*) FROM lg_complaint_order WHERE complainant_id = ?", user.personId()));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", user);
        out.put("person", person);
        out.put("stats", stats);
        return ApiResult.ok(out);
    }

    private long countOne(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }
}
