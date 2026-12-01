package com.campus.clinic.web;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.common.ApiResponse;
import com.campus.clinic.service.AuthService;
import com.campus.clinic.service.ClinicService;
import com.campus.clinic.service.CodingService;
import com.campus.clinic.service.PortalService;
import com.campus.clinic.service.StaffService;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final AuthService auth;
    private final ClinicService clinic;
    private final PortalService portal;
    private final StaffService staff;
    private final CodingService codes;
    private final List<SseEmitter> streams = new CopyOnWriteArrayList<>();

    public ApiController(AuthService auth, ClinicService clinic, PortalService portal, StaffService staff, CodingService codes) {
        this.auth = auth;
        this.clinic = clinic;
        this.portal = portal;
        this.staff = staff;
        this.codes = codes;
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 20000)
    public void heartbeat() {
        for (SseEmitter emitter : streams) {
            try {
                emitter.send(SseEmitter.event().comment("heartbeat"));
            } catch (Exception error) {
                streams.remove(emitter);
            }
        }
    }

    private Map<String, Object> ok(Object data) {
        return ApiResponse.ok(codes.decorate(data));
    }

    private Map<String, Object> read(Map<String, Object> body) {
        return body == null ? Map.of() : body;
    }

    @GetMapping("/desktop-health")
    public Map<String, Object> health() {
        return ApiResponse.ok(Map.of("status", "ok", "engine", "spring-boot"));
    }

    @GetMapping(path = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        SseEmitter emitter = new SseEmitter(0L);
        streams.add(emitter);
        emitter.onCompletion(() -> streams.remove(emitter));
        emitter.onTimeout(() -> streams.remove(emitter));
        emitter.onError(error -> streams.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("refresh").data("{}"));
        } catch (Exception ignored) {
            streams.remove(emitter);
        }
        return emitter;
    }

    private void broadcast() {
        for (SseEmitter emitter : streams) {
            try {
                emitter.send(SseEmitter.event().name("refresh").data("{}"));
            } catch (Exception error) {
                streams.remove(emitter);
            }
        }
    }

    @GetMapping("/portal/me")
    public Map<String, Object> me(@RequestHeader(value = "Authorization", required = false) String header) {
        return ApiResponse.ok(auth.session(auth.bearer(header)));
    }

    @GetMapping("/portal/data")
    public Map<String, Object> data(@RequestHeader(value = "Authorization", required = false) String header) {
        return ok(portal.snapshot(auth.session(auth.bearer(header))));
    }

    @GetMapping("/portal/billing/queue")
    public Map<String, Object> billingQueue(@RequestHeader(value = "Authorization", required = false) String header) {
        auth.requirePermission(auth.session(auth.bearer(header), "staff"), "billing");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pending", portal.billingQueue());
        out.put("refunds", portal.refundQueue());
        return ok(out);
    }

    @GetMapping("/portal/billing/{id}")
    public Map<String, Object> billing(@PathVariable String id,
                                       @RequestHeader(value = "Authorization", required = false) String header) {
        auth.requirePermission(auth.session(auth.bearer(header), "staff"), "billing");
        return ok(portal.billing(id));
    }

    @PostMapping("/portal/actions/{action}")
    public Map<String, Object> action(@PathVariable String action, @RequestBody Map<String, Object> body,
                                      @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header));
        Map<String, Object> result = portal.action(user, action, read(body));
        afterWrite(user, action, read(body), result);
        return ok(result);
    }

    @GetMapping("/staff/context")
    public Map<String, Object> context(@RequestHeader(value = "Authorization", required = false) String header) {
        return ok(staff.context(auth.session(auth.bearer(header), "staff")));
    }

    @GetMapping("/staff/team")
    public Map<String, Object> teamGet(@RequestHeader(value = "Authorization", required = false) String header) {
        return ok(staff.team(auth.session(auth.bearer(header), "staff")));
    }

    @PostMapping("/staff/team")
    public Map<String, Object> teamCreate(@RequestBody Map<String, Object> body,
                                          @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.teamCreate(user, read(body));
        logWrite(user, "创建员工账号", result.get("staff_code"), result.get("name"));
        broadcast();
        return ok(result);
    }

    @PostMapping("/staff/team/{account}/update")
    public Map<String, Object> teamUpdate(@PathVariable String account, @RequestBody Map<String, Object> body,
                                          @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.teamUpdate(user, account, read(body));
        logWrite(user, "修改员工账号", result.get("staff_code"), result.get("name"));
        broadcast();
        return ok(result);
    }

    @PostMapping("/staff/team/{account}/delete")
    public Map<String, Object> teamDelete(@PathVariable String account,
                                          @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.teamDelete(user, account);
        logWrite(user, "删除员工账号", result.get("staff_code"), result.get("name"));
        broadcast();
        return ok(result);
    }

    @GetMapping("/staff/permission-requests")
    public Map<String, Object> myRequests(@RequestHeader(value = "Authorization", required = false) String header) {
        return ok(staff.myRequests(auth.session(auth.bearer(header), "staff")));
    }

    @GetMapping("/staff/permission-requests/all")
    public Map<String, Object> allRequests(@RequestHeader(value = "Authorization", required = false) String header) {
        return ok(staff.allRequests(auth.session(auth.bearer(header), "staff")));
    }

    @PostMapping("/staff/permission-requests")
    public Map<String, Object> requestCreate(@RequestBody Map<String, Object> body,
                                             @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.requestCreate(user, read(body));
        logWrite(user, "提交权限申请", Objects.toString(body == null ? "" : body.get("permission"), ""),
            Objects.toString(body == null ? "" : body.get("reason"), ""));
        broadcast();
        return ok(result);
    }

    @PostMapping("/staff/permission-requests/{id}/decide")
    public Map<String, Object> requestDecide(@PathVariable String id, @RequestBody Map<String, Object> body,
                                             @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.requestDecide(user, id, read(body));
        logWrite(user, "审批权限申请", id,
            (Objects.toString(body == null ? "" : body.get("action"), "") + " "
                + Objects.toString(body == null ? "" : body.get("note"), "")).trim());
        broadcast();
        return ok(result);
    }

    @GetMapping("/staff/audit")
    public Map<String, Object> audit(@RequestParam(required = false) String outcome,
                                     @RequestParam(required = false) String reviewed,
                                     @RequestParam(required = false) String role,
                                     @RequestHeader(value = "Authorization", required = false) String header) {
        return ok(staff.auditList(auth.session(auth.bearer(header), "staff"), outcome, reviewed, role));
    }

    @PostMapping("/staff/audit/{id}/review")
    public Map<String, Object> auditReview(@PathVariable String id,
                                           @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.auditReview(user, id);
        logWrite(user, "复核审计记录", id, "");
        return ok(result);
    }

    @GetMapping("/staff/pharmacy/overview")
    public Map<String, Object> pharmacyOverview(@RequestHeader(value = "Authorization", required = false) String header) {
        return ok(staff.pharmacyOverview(auth.session(auth.bearer(header), "staff")));
    }

    @PostMapping("/staff/purchases")
    public Map<String, Object> purchaseCreate(@RequestBody Map<String, Object> body,
                                              @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.purchaseCreate(user, read(body));
        logWrite(user, "发起药品采购", Objects.toString(body == null ? "" : body.get("drug_id"), ""),
            Objects.toString(body == null ? "" : body.get("supplier"), "") + "，数量 "
                + Objects.toString(body == null ? "" : body.get("quantity"), "0"));
        broadcast();
        return ok(result);
    }

    @PostMapping("/staff/purchases/{id}/cancel")
    public Map<String, Object> purchaseCancel(@PathVariable String id,
                                              @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        Map<String, Object> result = staff.purchaseCancel(user, id);
        logWrite(user, "取消采购单", id, "");
        broadcast();
        return ok(result);
    }

    @GetMapping("/overview")
    public Map<String, Object> overview(@RequestHeader(value = "Authorization", required = false) String header) {
        auth.session(auth.bearer(header), "staff");
        return ok(clinic.summary());
    }

    @GetMapping("/clinical/patients")
    public Map<String, Object> patients(@RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        List<String> permissions = auth.permissions(user);
        if (!permissions.contains("clinical") && !permissions.contains("billing")) {
            throw ApiException.forbidden("当前身份没有此操作权限");
        }
        return ok(clinic.patients());
    }

    @GetMapping("/clinical/encounters")
    public Map<String, Object> encounters(@RequestHeader(value = "Authorization", required = false) String header) {
        auth.requirePermission(auth.session(auth.bearer(header), "staff"), "clinical");
        return ok(clinic.visits());
    }

    @PostMapping("/clinical/encounters")
    public Map<String, Object> encounterCreate(@RequestBody Map<String, Object> body,
                                               @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "clinical");
        Map<String, Object> result = clinic.visitCreate(read(body));
        logWrite(user, "患者挂号", Objects.toString(body == null ? "" : body.get("name"), ""), "");
        broadcast();
        return ok(result);
    }

    @PostMapping("/clinical/encounters/{id}/actions")
    public Map<String, Object> encounterAction(@PathVariable String id, @RequestBody Map<String, Object> body,
                                               @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "clinical");
        Map<String, Object> result = clinic.visitAction(id, read(body));
        logWrite(user, label(Objects.toString(body == null ? "" : body.get("action"), "")), id, "");
        broadcast();
        return ok(result);
    }

    @GetMapping("/clinical/patients/{id}/restrictions")
    public Map<String, Object> restrictions(@PathVariable String id,
                                            @RequestHeader(value = "Authorization", required = false) String header) {
        requireMedicationReview(auth.session(auth.bearer(header), "staff"));
        return ok(clinic.restrictions(id, ""));
    }

    @GetMapping("/clinical/patients/{id}/recent-prescriptions")
    public Map<String, Object> recentPrescriptions(@PathVariable String id,
                                                   @RequestParam(required = false) String days,
                                                   @RequestParam(required = false) String exclude,
                                                   @RequestHeader(value = "Authorization", required = false) String header) {
        requireMedicationReview(auth.session(auth.bearer(header), "staff"));
        int span = 90;
        try {
            if (days != null && !days.isBlank()) span = Integer.parseInt(days.trim());
        } catch (NumberFormatException ignored) {
            span = 90;
        }
        return ok(clinic.recentPrescriptions(id, span, exclude == null ? "" : exclude));
    }

    @PostMapping("/clinical/prescriptions")
    public Map<String, Object> prescriptionCreate(@RequestBody Map<String, Object> body,
                                                  @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "clinical");
        Map<String, Object> result = clinic.prescriptionCreate(read(body));
        logWrite(user, "开立处方", Objects.toString(result.get("id"), ""), "");
        broadcast();
        return ok(result);
    }

    @GetMapping("/pharmacy-billing/drugs")
    public Map<String, Object> drugs(@RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        if (!any(auth.permissions(user), "pharmacy_view", "billing", "clinical")) {
            throw ApiException.forbidden("当前身份没有此操作权限");
        }
        return ok(clinic.drugs());
    }

    @GetMapping("/pharmacy-billing/prescriptions")
    public Map<String, Object> prescriptions(@RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        if (!any(auth.permissions(user), "pharmacy_view", "billing", "clinical")) {
            throw ApiException.forbidden("当前身份没有此操作权限");
        }
        return ok(clinic.prescriptions());
    }

    @PostMapping("/pharmacy-billing/prescriptions/{id}/actions")
    public Map<String, Object> prescriptionAction(@PathVariable String id, @RequestBody Map<String, Object> body,
                                                  @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        String action = Objects.toString(body == null ? "" : body.get("action"), "");
        auth.requirePermission(user, com.campus.clinic.service.StaffRules.prescriptionPermission(action));
        Map<String, Object> data = new java.util.LinkedHashMap<>(read(body));
        data.put("_reviewer", Objects.toString(user.get("account"), ""));
        Map<String, Object> result = clinic.prescriptionAction(id, data);
        logWrite(user, label(action), id, "");
        broadcast();
        return ok(result);
    }

    @GetMapping("/pharmacy-billing/stock")
    public Map<String, Object> stock(@RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        if (!any(auth.permissions(user), "pharmacy_view", "billing", "clinical")) {
            throw ApiException.forbidden("当前身份没有此操作权限");
        }
        return ok(clinic.batches());
    }

    @PostMapping("/pharmacy-billing/stock")
    public Map<String, Object> stockReceive(@RequestBody Map<String, Object> body,
                                            @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "inventory");
        Map<String, Object> result = staff.receiveStock(user, read(body));
        logWrite(user, "药品入库", Objects.toString(body == null ? "" : body.get("drug_id"), ""),
            "批号 " + Objects.toString(body == null ? "" : body.get("batch"), "—") + "，数量 "
                + Objects.toString(body == null ? "" : body.get("quantity"), "0"));
        broadcast();
        return ok(result);
    }

    @GetMapping("/health/records")
    public Map<String, Object> healthRecords(@RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "clinical");
        return ok(clinic.healthRecords());
    }

    @PostMapping("/health/records")
    public Map<String, Object> healthCreate(@RequestBody Map<String, Object> body,
                                            @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "clinical");
        Map<String, Object> result = clinic.healthCreate(read(body));
        logWrite(user, "登记健康事项", Objects.toString(body == null ? "" : body.get("patient_id"), ""), "");
        broadcast();
        return ok(result);
    }

    @PostMapping("/health/records/{id}/complete")
    public Map<String, Object> healthComplete(@PathVariable String id, @RequestBody Map<String, Object> body,
                                              @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "clinical");
        Map<String, Object> result = clinic.healthComplete(id, read(body));
        logWrite(user, "办结健康事项", id, "");
        broadcast();
        return ok(result);
    }

    @GetMapping("/operations/schedules")
    public Map<String, Object> schedules(@RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "operations");
        return ok(clinic.schedules());
    }

    @PostMapping("/operations/schedules")
    public Map<String, Object> scheduleCreate(@RequestBody Map<String, Object> body,
                                              @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "operations");
        Map<String, Object> result = clinic.scheduleCreate(read(body));
        logWrite(user, "新增医生排班", Objects.toString(body == null ? "" : body.get("doctor"), ""), "");
        broadcast();
        return ok(result);
    }

    @PostMapping("/operations/schedules/{id}/close")
    public Map<String, Object> scheduleClose(@PathVariable String id,
                                             @RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "operations");
        Map<String, Object> result = clinic.scheduleClose(id);
        logWrite(user, "关闭排班", id, "");
        broadcast();
        return ok(result);
    }

    @GetMapping("/operations/audit")
    public Map<String, Object> operationsAudit(@RequestHeader(value = "Authorization", required = false) String header) {
        Map<String, Object> user = auth.session(auth.bearer(header), "staff");
        auth.requirePermission(user, "audit");
        return ok(clinic.auditRecords());
    }

    private boolean any(List<String> permissions, String... values) {
        for (String value : values) {
            if (permissions.contains(value)) {
                return true;
            }
        }
        return false;
    }

    private void requireMedicationReview(Map<String, Object> user) {
        if (!any(auth.permissions(user), "clinical", "dispense")) {
            throw ApiException.forbidden("当前身份没有此操作权限");
        }
    }

    private String label(String action) {
        Map<String, String> labels = Map.ofEntries(
            Map.entry("start", "开始接诊"), Map.entry("complete", "完成就诊"), Map.entry("cancel", "取消挂号"),
            Map.entry("approve", "审核处方"), Map.entry("pay", "处方收费"), Map.entry("dispense", "发药出库"),
            Map.entry("supply-hold", "登记缺药"), Map.entry("supply-refund", "转收费退费"),
            Map.entry("supply-resume", "撤回退费转办"), Map.entry("refund", "处方退费"),
            Map.entry("quota", "调整号源"), Map.entry("schedule", "新增排班"), Map.entry("record", "保存病历"),
            Map.entry("exam", "保存体检"), Map.entry("vaccination-complete", "登记疫苗接种"),
            Map.entry("visit", "处理就诊"), Map.entry("prescription", "开立处方"), Map.entry("check", "申请检查"),
            Map.entry("publish", "发布检查报告"), Map.entry("reply", "回复问诊"));
        return labels.getOrDefault(action, action == null || action.isEmpty() ? "工作人员操作" : action);
    }

    private void logWrite(Map<String, Object> user, String action, Object target, Object detail) {
        if (user == null || !"staff".equals(String.valueOf(user.get("role")))) {
            return;
        }
        try {
            staff.logAudit(String.valueOf(user.get("account")), String.valueOf(user.get("name")),
                String.valueOf(user.get("staff_role")), action, Objects.toString(target, ""),
                Objects.toString(detail, ""), "ok");
        } catch (Exception ignored) {
            // 审计失败不影响业务结果
        }
    }

    private void afterWrite(Map<String, Object> user, String action, Map<String, Object> body, Map<String, Object> result) {
        logWrite(user, label(action), Objects.toString(result.get("id"), ""), "");
        broadcast();
    }
}
