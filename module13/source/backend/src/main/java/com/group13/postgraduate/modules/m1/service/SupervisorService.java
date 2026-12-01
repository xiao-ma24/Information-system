package com.group13.postgraduate.modules.m1.service;

import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorProfile;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorApplication;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorStudent;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorResume;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface SupervisorService {
    SupervisorSearchResponse search(SupervisorSearchRequest query);
    SupervisorFilters filters();
    SupervisorProfile find(String teacherId);
    StudentSupervisorState mine();
    List<SupervisorApplication> applications();
    SupervisorApplication apply(SupervisorApplicationRequest request, MultipartFile resume);
    Download resume(String applicationId);
    record Download(SupervisorResume metadata, byte[] bytes) {}
    SupervisorApplication review(String applicationId, SupervisorDecisionRequest request);
    List<SupervisorStudent> students(String teacherId);
    List<SupervisorStudent> myStudents();
}
