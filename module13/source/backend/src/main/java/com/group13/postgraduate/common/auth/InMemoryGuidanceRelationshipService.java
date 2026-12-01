package com.group13.postgraduate.common.auth;

import java.util.Map;

import com.group13.postgraduate.common.auth.GuidanceRelationshipService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("in-memory & !auth-mysql")
public class InMemoryGuidanceRelationshipService implements GuidanceRelationshipService {
    private final Map<String, String> supervisors = Map.of(
            "M202441093", "E202600001", "M202441094", "E202600003");

    @Override
    public boolean isActiveSupervisor(String teacherId, String studentId) {
        return teacherId != null && teacherId.equals(supervisors.get(studentId));
    }
}
