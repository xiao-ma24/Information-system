package com.group13.postgraduate.modules.m1.service;

import java.util.List;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.StudentReference;

public interface AcademicActivityService {
    List<StudentReference> students();
    List<AcademicActivityResponse> list(String studentId);
    AcademicActivityResponse find(String id);
    AcademicActivityResponse create(AcademicActivityRequest input);
    AcademicActivityResponse update(String id, AcademicActivityRequest input);
    void delete(String id);
}
