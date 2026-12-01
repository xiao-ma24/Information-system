package com.ustb.logistics.module.auth;

/**
 * 当前登录用户。
 *
 * 系统面向角色只有 5 个（与数据字典 lg_query_auth.role_code 一致）：
 *   学生 / 教职工 / 后勤员工 / 部门管理员 / 系统管理员
 *
 * 「财务」「宿管」这类差别不另立角色，而是通过 department + position 在系统内部判断
 * （见 AccessService 的 canBudgetCheck / isDormManager 等方法）。
 *
 * 前三个字段与 DBA《接入通知》建议的 CurrentUser 保持一致；
 * 后三个字段是本地实现补充的，用于数据范围过滤与动作级鉴权。
 */
public record CurrentUser(
        String userId,
        String role,
        String businessId,
        Long personId,
        String name,
        String department,
        String position
) {
}
