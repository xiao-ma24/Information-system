package com.group13.postgraduate.modules.m1.service;

import java.util.List;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import org.springframework.web.multipart.MultipartFile;

public interface AssessmentSubmissionService {
    List<AssessmentReviewCriterion> criteria(AssessmentStage stage);
    List<com.group13.postgraduate.modules.m1.model.entity.StudentReference> students();
    List<AssessmentSubmissionResponse> list(AssessmentStage stage, String studentId);
    AssessmentSubmissionResponse find(AssessmentStage stage, String id);
    AssessmentSubmissionResponse create(AssessmentStage stage, AssessmentSubmissionRequest input);
    AssessmentSubmissionResponse update(AssessmentStage stage, String id, AssessmentSubmissionRequest input);
    void delete(AssessmentStage stage, String id);
    AssessmentSubmissionResponse submit(AssessmentStage stage, String id);
    AssessmentSubmissionResponse review(AssessmentStage stage, String id, AssessmentDecisionRequest input, boolean admin);
    AssessmentMaterial upload(AssessmentStage stage, String id, String kind, MultipartFile file);
    void removeMaterial(AssessmentStage stage, String id, String materialId);
    record Download(AssessmentMaterial metadata, byte[] bytes) {}
    Download download(AssessmentStage stage, String id, String materialId);
}
