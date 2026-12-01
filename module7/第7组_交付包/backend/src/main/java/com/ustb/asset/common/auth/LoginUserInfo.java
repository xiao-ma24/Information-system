package com.ustb.asset.common.auth;

import java.util.List;

/**
 * 登录用户信息
 *
 * @param empId       工号
 * @param empName     姓名
 * @param orgId       部门编号
 * @param orgName     部门名称
 * @param title       职称
 * @param roleId      角色编号
 * @param roleName    角色名称
 * @param isManager   是否管理人员（可审核）
 * @param permissions 权限点列表
 */
public record LoginUserInfo(
        String empId,
        String empName,
        String orgId,
        String orgName,
        String title,
        Long roleId,
        String roleName,
        boolean isManager,
        List<String> permissions
) {

    /** 是否普通教师（只能看自己） */
    public boolean isTeacher() {
        return !isManager;
    }
}