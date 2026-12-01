package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import com.group13.postgraduate.common.auth.ConfirmedSupervisorSource;
import com.group13.postgraduate.modules.m1.model.entity.*;

public interface SupervisorSelectionRepository extends ConfirmedSupervisorSource {
    List<SupervisorApplication> studentApplications(String studentId);
    List<SupervisorApplication> teacherApplications(String teacherId);
    SupervisorApplication find(String applicationId);
    SupervisorApplication apply(SupervisorStudent student, SupervisorProfile teacher, SupervisorResume resume, byte[] bytes);
    byte[] resume(String applicationId);
    SupervisorApplication review(String applicationId, String teacherId, boolean approved, String opinion);
}
