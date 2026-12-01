package com.ustb.asset.common.auth;

import com.ustb.asset.common.exception.ForbiddenException;

/**
 * 权限校验工具
 * <p>
 * 在 Service 或 Controller 里调用，对不适用的角色直接抛出业务异常。
 * <p>
 * 用法：
 * <pre>
 *   Permission.checkManager();              // 必须是管理人员
 *   Permission.checkSelfOrManager(empId);   // 只能看自己，或管理员可看全部
 * </pre>
 */
public final class Permission {

    private Permission() {
    }

    /** 要求已登录 */
    public static LoginUserInfo requireLogin() {
        LoginUserInfo u = LoginContext.get();
        if (u == null) {
            throw new ForbiddenException("请先登录");
        }
        return u;
    }

    /** 要求是管理人员（可审核） */
    public static LoginUserInfo checkManager() {
        LoginUserInfo u = requireLogin();
        if (!u.isManager()) {
            throw new ForbiddenException("权限不足：该操作仅限资产管理人员");
        }
        return u;
    }

    /** 要求是管理人员或财务人员（可看全局账单） */
    public static LoginUserInfo checkFinanceOrManager() {
        LoginUserInfo u = requireLogin();
        if (!u.isManager()) {
            throw new ForbiddenException("权限不足：该操作仅限管理或财务人员");
        }
        return u;
    }

    /**
     * 校验：要么查自己，要么是管理员。
     * 普通教师查别人的数据会被拒绝。
     */
    public static LoginUserInfo checkSelfOrManager(String targetEmpId) {
        LoginUserInfo u = requireLogin();
        if (u.isManager()) {
            return u;
        }
        if (!u.empId().equals(targetEmpId)) {
            throw new ForbiddenException("权限不足：只能查看本人的数据");
        }
        return u;
    }

    /**
     * 取查询用的工号：
     * 管理员可以传任意工号（null 表示查全部）；普通教师强制为自己。
     */
    public static String effectiveEmpId(String requestEmpId) {
        LoginUserInfo u = requireLogin();
        if (u.isManager()) {
            return requestEmpId;
        }
        return u.empId();
    }
}