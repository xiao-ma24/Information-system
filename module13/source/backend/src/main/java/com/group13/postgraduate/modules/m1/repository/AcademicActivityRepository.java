package com.group13.postgraduate.modules.m1.repository;

import java.util.List;
import java.util.Optional;
import com.group13.postgraduate.modules.m1.model.entity.AcademicActivity;
import com.group13.postgraduate.modules.m1.model.entity.StudentReference;
import com.group13.postgraduate.modules.m1.model.dto.AcademicActivityRequest;

public interface AcademicActivityRepository {
    List<AcademicActivity> list(List<String> studentIds);
    Optional<AcademicActivity> find(String id);
    AcademicActivity create(StudentReference student, AcademicActivityRequest input);
    boolean update(String id, String studentId, AcademicActivityRequest input);
    boolean delete(String id, String studentId);
}
