package com.ustb.logistics.module.auth;

import com.ustb.logistics.common.BizException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色常量、动作权限判断与数据范围控制。
 *
 * ── 设计口径 ────────────────────────────────────────────────
 * 系统面向角色只有 5 个（数据字典已确定，不新增）：
 *   学生 / 教职工 / 后勤员工 / 部门管理员 / 系统管理员
 *
 * 「财务」「宿舍管理」这类细分不另立角色，而是在系统内部用
 * 「角色 + 部门 + 岗位」组合判断：
 *   财务室的人        → 预算核对、收费相关（canBudgetCheck / isFinance）
 *   计划管理科的人     → 计划核对（canPlanCheck）
 *   物业+宿管岗的人    → 宿舍业务（isDormManager）
 *   其余部门管理员     → 审批、派发工单、编制排班
 *
 * 这样对外只报 5 个角色，系统内部仍然精确到人。
 * ───────────────────────────────────────────────────────────
 */
@Service
public class AccessService {

    // ---------------- 角色常量（与数据字典一致，共 5 个） ----------------
    public static final String STUDENT = "学生";
    public static final String TEACHER = "教职工";
    public static final String STAFF = "后勤员工";
    public static final String DEPT_ADMIN = "部门管理员";
    public static final String SYS_ADMIN = "系统管理员";

    /** 服务对象：只看本人 */
    public static final Set<String> SELF_ONLY = Set.of(STUDENT, TEACHER);

    /** 后勤内部人员：可进入申领、排班等内部模块 */
    public static final Set<String> INTERNAL = Set.of(STAFF, DEPT_ADMIN, SYS_ADMIN);

    /** 财务室（按部门识别，不是角色） */
    private static final String DEPT_FINANCE = "财务室";
    /** 计划管理科 */
    private static final String DEPT_PLAN = "计划管理科";
    /** 物业服务中心 */
    private static final String DEPT_PROPERTY = "物业服务中心";
    /** 办公室：负责工单派发调度、公告审核、排班主管 */
    private static final String DEPT_OFFICE = "办公室";

    private final CurrentUserService currentUserService;

    public AccessService(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    // ---------------- 基础 ----------------

    public CurrentUser current() {
        return currentUserService.current();
    }

    public boolean isSelfOnly(CurrentUser u) {
        return u != null && SELF_ONLY.contains(u.role());
    }

    public boolean isInternal(CurrentUser u) {
        return u != null && INTERNAL.contains(u.role());
    }

    /** 校内停车自助服务：仅老师（系统角色「教职工」），数据范围始终为本人。 */
    public boolean canUseTeacherParking(CurrentUser u) {
        return u != null && TEACHER.equals(u.role());
    }

    public boolean isDeptAdmin(CurrentUser u) {
        return u != null && DEPT_ADMIN.equals(u.role());
    }

    public boolean isSysAdmin(CurrentUser u) {
        return u != null && SYS_ADMIN.equals(u.role());
    }

    // ---------------- 细分能力（角色 + 部门 + 岗位） ----------------

    private String dept(CurrentUser u) {
        return u == null || u.department() == null ? "" : u.department();
    }

    private String pos(CurrentUser u) {
        return u == null || u.position() == null ? "" : u.position();
    }

    /** 财务室人员：无论角色，只要在财务室 */
    public boolean isFinance(CurrentUser u) {
        return isInternal(u) && dept(u).contains(DEPT_FINANCE);
    }

    /** 物业服务中心负责人（含宿管岗）：负责宿舍台账与入住退宿（第二批用） */
    public boolean isDormManager(CurrentUser u) {
        return isInternal(u) && dept(u).contains(DEPT_PROPERTY)
                && (pos(u).contains("负责人") || pos(u).contains("宿管"));
    }

    /** 是否办公室人员（调度中枢） */
    public boolean isOffice(CurrentUser u) {
        // 系统管理员虽然也在办公室，但不参与业务调度
        return isInternal(u) && !isSysAdmin(u) && dept(u).contains(DEPT_OFFICE);
    }

    /** 派发工单 / 取消任意工单：只有办公室（调度） */
    public boolean canDispatch(CurrentUser u) {
        return isOffice(u);
    }

    public boolean canCancelAnyRepair(CurrentUser u) {
        return isOffice(u);
    }

    /** 申请住宿 / 退宿：只面向学生，教职工不参与学生公寓分配 */
    public boolean canApplyDorm(CurrentUser u) {
        return "学生".equals(u.role());
    }

    /** 提交报修：只有服务对象（学生、教职工） */
    public boolean canSubmitRepair(CurrentUser u) {
        return isSelfOnly(u);
    }

    /** 审批申领（单位负责人）：岗位为主任 / 处长 / 科长，且不属于财务室 */
    public boolean canApproveRequisition(CurrentUser u) {
        if (!isInternal(u) || isFinance(u)) {
            return false;
        }
        String p = pos(u);
        return p.contains("主任") || p.contains("处长") || p.contains("科长");
    }

    /** 计划核对：部门管理员，且在计划管理科 */
    public boolean canPlanCheck(CurrentUser u) {
        return isDeptAdmin(u) && dept(u).contains(DEPT_PLAN);
    }

    /** 预算核对：财务室 */
    public boolean canBudgetCheck(CurrentUser u) {
        return isFinance(u);
    }

    /** 车辆管理中心负责人：车辆台账、包年车辆、通勤班次编制 */
    public boolean canManageVehicles(CurrentUser u) {
        return isDeptAdmin(u) && dept(u).contains("车辆管理中心");
    }

    /** 编制 / 删除排班：只有办公室（排班主管科室） */
    public boolean canManageSchedule(CurrentUser u) {
        return isOffice(u);
    }

    /** 提交申领：后勤员工、部门管理员 */
    public boolean canSubmitRequisition(CurrentUser u) {
        return u != null && (STAFF.equals(u.role()) || DEPT_ADMIN.equals(u.role()));
    }

    /** 报修列表：可看全校（部门管理员、系统管理员） */
    public boolean canViewAllRepairs(CurrentUser u) {
        return isDeptAdmin(u) || isSysAdmin(u);
    }

    /** 报修列表：按本部门 + 未分配 + 本人 */
    public boolean canViewDeptRepairs(CurrentUser u) {
        return STAFF.equals(u == null ? null : u.role());
    }

    /** 通用断言：条件不满足则 403 */
    public void require(boolean allowed, CurrentUser u, String action) {
        if (!allowed) {
            throw new BizException(403,
                    "角色「%s」不能%s".formatted(u == null ? "未登录" : u.role(), action));
        }
    }

    // ---------------- 报修 ----------------

    /**
     * 列表可见范围：
     *   学生 / 教职工      → 只返回本人
     *   后勤员工           → 本部门 + 未分配 + 本人（SQL 过滤）
     *   部门管理员/系统管理员 → 全校
     */
    public Long effectiveReporterId(CurrentUser user, Long requested) {
        if (isSelfOnly(user)) {
            return user.personId();
        }
        if (canViewDeptRepairs(user)) {
            return null;
        }
        return requested;
    }

    /** 校验某条工单当前用户能否看到 */
    public void assertRepairVisible(CurrentUser user, Map<String, Object> row) {
        if (canViewAllRepairs(user)) {
            return;
        }
        long me = user.personId();
        Long reporter = num(row.get("reporter_id"));
        Long handler = num(row.get("handler_id"));

        if (isSelfOnly(user)) {
            if (reporter == null || reporter != me) {
                throw new BizException(403, "只能查看自己的报修工单");
            }
            return;
        }

        if (handler == null) {
            return;
        }
        if (handler == me) {
            return;
        }
        Object handlerDept = row.get("handler_department");
        if (handlerDept != null && handlerDept.equals(user.department())) {
            return;
        }
        throw new BizException(403, "只能查看本部门或与自己相关的报修工单");
    }

    /** 完成只能由处理人本人操作 */
    public void requireHandler(CurrentUser user, Map<String, Object> row) {
        Long handler = num(row.get("handler_id"));
        if (handler == null || !handler.equals(user.personId())) {
            throw new BizException(403, "只有该工单的处理人本人才能完成工单");
        }
    }

    /** 取消：报修人本人（未受理前）或部门管理员（财务室除外） */
    public void requireReporterOrDeptAdmin(CurrentUser user, Map<String, Object> row) {
        if (canCancelAnyRepair(user)) {
            return;
        }
        Long reporter = num(row.get("reporter_id"));
        if (reporter == null || !reporter.equals(user.personId())) {
            throw new BizException(403, "只有报修人本人或部门管理员可以取消工单");
        }
        int status = ((Number) row.get("repair_status")).intValue();
        if (status != 0) {
            throw new BizException("工单已被受理，请由部门管理员取消");
        }
    }

    // ---------------- 工具 ----------------

    private Long num(Object v) {
        if (v == null) {
            return null;
        }
        return ((Number) v).longValue();
    }

    /** 对外的角色清单（5 个，与数据字典一致） */
    public static List<String> allRoles() {
        return List.of(STUDENT, TEACHER, STAFF, DEPT_ADMIN, SYS_ADMIN);
    }
}
