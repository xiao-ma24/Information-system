package com.ustb.logistics.module.dorm;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.util.CodeGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 宿舍管理服务。
 *
 * 主流程：
 *   住宿申请 → 公寓管理员审批（可同时指定床位）→ 办理入住 → 生成入住记录、床位占用
 *   退宿申请 → 审批 → 办理退宿 → 关闭入住记录、释放床位、记录结算金额
 *   调换     → 公寓管理员直接办理 → 更新入住记录的床位、旧床位释放、新床位占用
 */
@Service
public class DormService {

    private static final int APPLY_DORM = 1;      // 住宿申请
    private static final int APPLY_CHECKOUT = 2;  // 退宿申请

    private static final int APPROVE_PENDING = 0;
    private static final int APPROVE_PASS = 1;

    private final DormRepository repo;
    private final CodeGenerator codeGenerator;
    private final com.ustb.logistics.module.charge.ChargeService chargeService;
    public DormService(DormRepository repo, CodeGenerator codeGenerator, com.ustb.logistics.module.charge.ChargeService chargeService) {
        this.repo = repo;
        this.codeGenerator = codeGenerator;
        this.chargeService = chargeService;
    }

    // ---------------- 台账 ----------------

    public Map<String, Object> overview() {
        return repo.overview();
    }

    public List<Map<String, Object>> buildings() {
        return repo.buildings();
    }

    public List<Map<String, Object>> rooms(Long buildingId, Integer status) {
        return repo.rooms(buildingId, status);
    }

    public List<Map<String, Object>> beds(Long dormId) {
        return repo.beds(dormId);
    }

    public List<Map<String, Object>> freeBeds(Long buildingId) {
        return repo.freeBeds(buildingId);
    }

    public List<Map<String, Object>> checkins(Long personId, String dateFrom, String dateTo) {
        return repo.checkins(personId, dateFrom, dateTo);
    }

    public List<Map<String, Object>> changes(String dateFrom, String dateTo) {
        return repo.changes(dateFrom, dateTo);
    }

    public List<Map<String, Object>> checkouts(String dateFrom, String dateTo) {
        return repo.checkouts(dateFrom, dateTo);
    }

    // ---------------- 申请 ----------------

    public PageResult<Map<String, Object>> applies(Integer status, Integer type, Long applicantId,
                                                   String dateFrom, String dateTo,
                                                   Integer page, Integer size) {
        int p = (page == null || page < 1) ? 1 : page;
        int s = (size == null || size < 1 || size > 100) ? 10 : size;
        long total = repo.applyCount(status, type, applicantId, dateFrom, dateTo);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : repo.applies(status, type, applicantId, dateFrom, dateTo, (p - 1) * s, s);
        return PageResult.of(rows, total, p, s);
    }

    public Map<String, Object> applyDetail(Long id) {
        Map<String, Object> row = repo.applyById(id);
        if (row == null) {
            throw new BizException(404, "住宿申请不存在：" + id);
        }
        return row;
    }

    @Transactional
    public Map<String, Object> submitApply(Integer applyType, Long applicantId, String department,
                                          String semester, String roomType, String expectCheckin,
                                          String expectCheckout, String reason) {
        if (applyType == null || (applyType != APPLY_DORM && applyType != APPLY_CHECKOUT)) {
            throw new BizException("申请类型只能是 1 住宿 或 2 退宿");
        }
        if (reason == null || reason.isBlank()) {
            throw new BizException("请填写申请原因");
        }
        if (applyType == APPLY_DORM) {
            if (expectCheckin == null || expectCheckin.isBlank()) {
                throw new BizException("住宿申请必须填写期望入住日期");
            }
            if (repo.activeCheckinByPerson(applicantId) != null) {
                throw new BizException("该人员已有在住记录，无需再次申请住宿");
            }
            if (repo.checkinCount(applicantId) == 0) {
                throw new BizException("新生入住由学校统一安排，本系统只受理退宿后重新申请住宿");
            }
        } else {
            if (expectCheckout == null || expectCheckout.isBlank()) {
                throw new BizException("退宿申请必须填写期望退宿日期");
            }
            if (repo.activeCheckinByPerson(applicantId) == null) {
                throw new BizException("该人员当前没有在住记录，无法申请退宿");
            }
        }

        Long nextId = repo.maxApplyId() + 1;
        String no = codeGenerator.next("ZS");
        repo.insertApply(nextId, no, applyType, applicantId, department, semester, roomType,
                blankToNull(expectCheckin), blankToNull(expectCheckout), reason.trim());
        return applyDetail(nextId);
    }

    /**
     * 审批：通过时住宿申请可以同时指定床位。
     */
    @Transactional
    public Map<String, Object> approve(Long id, Long approverId, boolean pass, String opinion, Long bedId) {
        Map<String, Object> apply = applyDetail(id);
        int status = ((Number) apply.get("approve_status")).intValue();
        if (status != APPROVE_PENDING) {
            throw new BizException("该申请已处理过，不能重复审批");
        }
        if (!pass && (opinion == null || opinion.isBlank())) {
            throw new BizException("驳回时必须填写审批意见");
        }
        if (pass && ((Number) apply.get("apply_type")).intValue() == APPLY_DORM && bedId == null
                && apply.get("bed_id") == null) {
            throw new BizException("住宿申请通过时必须指定床位");
        }
        repo.approveApply(id, approverId, pass ? APPROVE_PASS : 2, opinion,
                bedId != null ? bedId : null);
        if (pass) {
            int type = ((Number) apply.get("apply_type")).intValue();
            Long applicant = ((Number) apply.get("applicant_id")).longValue();
            if (type == APPLY_DORM) {
                checkin(id, approverId, null);
                // 住宿申请通过即生成一学年住宿费账单
                chargeService.generateManual(applicant, "住宿费", null, 1,
                        String.valueOf(apply.get("semester")), null, "住宿申请 " + apply.get("apply_no"));
            } else {
                // 退宿：在读不足半年可退本学年住宿费；超过半年不退
                var checkin = repo.activeCheckinByPerson(applicant);
                if (checkin != null && checkin.get("checkin_date") != null) {
                    String sem = String.valueOf(apply.get("semester"));
                    java.time.LocalDate termStart = java.time.LocalDate.of(Integer.parseInt(sem.substring(0, 4)), 9, 1);
                    java.time.LocalDate mid = termStart.plusMonths(6);
                    if (java.time.LocalDate.now().isBefore(mid)) {
                        var bill = chargeService.latestBill(applicant, "住宿费");
                        if (bill != null) {
                            chargeService.refundBill(((Number) bill.get("charge_id")).longValue(), approverId);
                        }
                    }
                }
                checkout(id, approverId, 0, null, null, "审批通过自动办理退宿");
            }
        }
        return applyDetail(id);
    }

    // ---------------- 入住 ----------------

    @Transactional
    public Map<String, Object> checkin(Long applyId, Long operatorId, String checkinDate) {
        Map<String, Object> apply = applyDetail(applyId);
        int type = ((Number) apply.get("apply_type")).intValue();
        int status = ((Number) apply.get("approve_status")).intValue();
        if (type != APPLY_DORM) {
            throw new BizException("只有住宿申请才能办理入住");
        }
        if (status != APPROVE_PASS) {
            throw new BizException("申请未通过审批，不能办理入住");
        }
        Long bedId = apply.get("bed_id") == null ? null : ((Number) apply.get("bed_id")).longValue();
        if (bedId == null) {
            throw new BizException("该申请尚未分配床位，请先审批并指定床位");
        }
        Object personIdObj = apply.get("applicant_id");
        Long personId = ((Number) personIdObj).longValue();
        if (repo.activeCheckinByPerson(personId) != null) {
            throw new BizException("该人员已有在住记录");
        }
        // 床位必须空闲
        List<Map<String, Object>> bedRows = repo.freeBeds(null).stream()
                .filter(b -> ((Number) b.get("bed_id")).longValue() == bedId)
                .toList();
        if (bedRows.isEmpty()) {
            throw new BizException("该床位已被占用或停用，请重新指定");
        }

        Long nextId = repo.maxCheckinId() + 1;
        repo.insertCheckin(nextId, applyId, personId, bedId,
                checkinDate == null || checkinDate.isBlank() ? LocalDate.now().toString() : checkinDate,
                operatorId);
        repo.setBedStatus(bedId, 1);
        return applyDetail(applyId);
    }

    // ---------------- 退宿 ----------------

    @Transactional
    public Map<String, Object> checkout(Long applyId, Long operatorId, Integer itemCheck,
                                        BigDecimal settlement, String checkoutDate, String remark) {
        Map<String, Object> apply = applyDetail(applyId);
        int type = ((Number) apply.get("apply_type")).intValue();
        int status = ((Number) apply.get("approve_status")).intValue();
        if (type != APPLY_CHECKOUT) {
            throw new BizException("只有退宿申请才能办理退宿");
        }
        if (status != APPROVE_PASS) {
            throw new BizException("申请未通过审批，不能办理退宿");
        }
        Long personId = ((Number) apply.get("applicant_id")).longValue();
        Map<String, Object> active = repo.activeCheckinByPerson(personId);
        if (active == null) {
            throw new BizException("该人员当前没有在住记录，无法办理退宿");
        }
        Long bedId = ((Number) active.get("bed_id")).longValue();

        Long nextId = repo.maxCheckoutId() + 1;
        repo.insertCheckout(nextId, personId, bedId, applyId,
                itemCheck == null ? 0 : itemCheck,
                settlement == null ? BigDecimal.ZERO : settlement,
                checkoutDate == null || checkoutDate.isBlank() ? LocalDate.now().toString() : checkoutDate,
                operatorId, remark);
        repo.closeCheckin(((Number) active.get("checkin_id")).longValue());
        repo.setBedStatus(bedId, 0);
        return applyDetail(applyId);
    }

    // ---------------- 调换 ----------------

    @Transactional
    public Map<String, Object> change(Long personId, Long newBedId, String reason, Long approverId) {
        if (personId == null || newBedId == null) {
            throw new BizException("请选择人员和新床位");
        }
        if (reason == null || reason.isBlank()) {
            throw new BizException("请填写调换原因");
        }
        Map<String, Object> active = repo.activeCheckinByPerson(personId);
        if (active == null) {
            throw new BizException("该人员当前没有在住记录，无法调换");
        }
        Long oldBedId = ((Number) active.get("bed_id")).longValue();
        if (oldBedId.equals(newBedId)) {
            throw new BizException("新床位不能与原床位相同");
        }
        List<Map<String, Object>> free = repo.freeBeds(null);
        boolean ok = free.stream().anyMatch(b -> ((Number) b.get("bed_id")).longValue() == newBedId);
        if (!ok) {
            throw new BizException("目标床位已被占用或停用");
        }

        Long nextId = repo.maxChangeId() + 1;
        repo.insertChange(nextId, personId, oldBedId, newBedId, reason.trim(), approverId,
                LocalDate.now().toString());
        repo.moveCheckin(((Number) active.get("checkin_id")).longValue(), newBedId);
        repo.setBedStatus(oldBedId, 0);
        repo.setBedStatus(newBedId, 1);
        return Map.of("changeId", nextId, "oldBedId", oldBedId, "newBedId", newBedId);
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
