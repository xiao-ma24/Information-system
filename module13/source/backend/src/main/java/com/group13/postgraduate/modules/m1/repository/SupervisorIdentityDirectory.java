package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import com.group13.postgraduate.common.auth.CurrentUser;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorStudent;

public interface SupervisorIdentityDirectory {
    Optional<SupervisorStudent> student(String studentId);
    List<SupervisorStudent> students();
    List<SupervisorStudent> managedStudents(CurrentUser admin);
    Optional<String> legacyTeacher(String studentId);
    boolean teacherEnabled(String teacherId);
}
