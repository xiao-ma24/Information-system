package com.group13.postgraduate.common.auth;

import com.group13.postgraduate.common.api.ApiException;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationService {
    private final CurrentUserService users;
    private final GuidanceRelationshipService relationships;

    public AuthorizationService(CurrentUserService users, GuidanceRelationshipService relationships) {
        this.users = users;
        this.relationships = relationships;
    }

    public CurrentUser requirePermission(Permission permission) {
        var user = users.current();
        if (!user.permissions().contains(permission)) {
            throw ApiException.forbidden();
        }
        return user;
    }

    public void requireRole(Role role) {
        if (users.current().role() != role) {
            throw ApiException.forbidden();
        }
    }

    // 仅适用于本人、指导学生或管理范围内的学生记录；岗位申请等另按业务职责校验。
    public void requireStudentRecordAccess(BusinessModule module, String studentId,
            String unitId, String batchId) {
        var user = users.current();
        boolean allowed = switch (user.role()) {
            case STUDENT -> user.businessId().equals(studentId);
            case TEACHER -> relationships.isActiveSupervisor(user.businessId(), studentId);
            case ADMIN -> user.managementScopes().contains(new ManagementScope(module, unitId, batchId));
        };
        if (!allowed) {
            throw ApiException.forbidden();
        }
    }
}
