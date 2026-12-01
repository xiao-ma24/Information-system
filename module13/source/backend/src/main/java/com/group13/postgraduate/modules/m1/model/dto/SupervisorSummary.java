package com.group13.postgraduate.modules.m1.model.dto;

import com.group13.postgraduate.modules.m1.model.entity.SupervisorProfile;

public record SupervisorSummary(String teacherId, String name, String department, String major,
        String title, String supervisorType, String researchDirections) {
    public static SupervisorSummary from(SupervisorProfile profile) {
        return new SupervisorSummary(profile.teacherId(), profile.name(), profile.department(), profile.major(),
                profile.title(), profile.supervisorType(), profile.researchDirections());
    }
}
