package com.group13.postgraduate.common.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("!in-memory & !auth-mysql")
public class UnavailableGuidanceRelationshipService implements GuidanceRelationshipService {
    @Override
    public boolean isActiveSupervisor(String teacherId, String studentId) {
        // 外部来源尚未接入；不能把未知关系当成有效指导关系。
        return false;
    }
}
