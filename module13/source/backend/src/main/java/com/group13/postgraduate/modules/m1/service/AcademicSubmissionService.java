package com.group13.postgraduate.modules.m1.service;

import java.util.List;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.AcademicMaterial;
import org.springframework.web.multipart.MultipartFile;

public interface AcademicSubmissionService {
    List<AcademicSubmissionResponse> list(String studentId);
    AcademicSubmissionResponse find(String id);
    AcademicSubmissionResponse create(AcademicSubmissionRequest input);
    AcademicSubmissionResponse update(String id, AcademicSubmissionRequest input);
    void delete(String id);
    AcademicSubmissionResponse submit(String id);
    AcademicSubmissionResponse review(String id, AcademicReviewRequest input, boolean admin);
    AcademicMaterial upload(String id, MultipartFile file);
    void removeMaterial(String id, String materialId);
    record Download(AcademicMaterial metadata, byte[] bytes) {}
    Download download(String id, String materialId);
}
