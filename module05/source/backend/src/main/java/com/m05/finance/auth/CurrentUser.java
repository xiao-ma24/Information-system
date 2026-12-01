package com.m05.finance.auth;

import com.m05.finance.dto.Dtos;
import java.util.List;

/** 通知建议的唯一“当前用户”入口：集成时只替换本接口实现。 */
public record CurrentUser(String userId, String role, String businessId, String name, String roleName,
                          String dept, List<String> perms) {
    public static CurrentUser from(Dtos.User user) {
        return new CurrentUser(user.username(), user.roleCode(), user.no(), user.name(),
                user.roleName(), user.dept(), user.perms());
    }

    public Dtos.User toDto() {
        return new Dtos.User(userId, name, businessId, role, roleName, dept, perms);
    }
}
