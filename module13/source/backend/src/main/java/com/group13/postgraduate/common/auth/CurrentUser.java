package com.group13.postgraduate.common.auth;

import java.util.Objects;
import java.util.Set;

public record CurrentUser(String userId, Role role, String businessId,
        Set<Permission> permissions, Set<ManagementScope> managementScopes) {
    public CurrentUser {
        if (userId == null || userId.isBlank() || businessId == null || businessId.isBlank()) {
            throw new IllegalArgumentException("账号及业务身份不能为空");
        }
        Objects.requireNonNull(role);
        permissions = Set.copyOf(permissions);
        managementScopes = Set.copyOf(managementScopes);
    }
}
