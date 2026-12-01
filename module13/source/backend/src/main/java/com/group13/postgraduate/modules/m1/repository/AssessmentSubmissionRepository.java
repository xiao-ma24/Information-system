package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import java.util.function.Function;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.model.dto.AssessmentSubmissionRequest;

public interface AssessmentSubmissionRepository {
    List<AssessmentSubmission> list(AssessmentStage stage, List<String> studentIds);
    Optional<AssessmentSubmission> find(AssessmentStage stage, String id);
    AssessmentSubmission create(AssessmentStage stage, StudentReference student, AssessmentSubmissionRequest input);
    <T> T locked(AssessmentStage stage, String id, Function<AssessmentSubmission,T> action);
    void update(String id, AssessmentSubmissionRequest input);
    void delete(String id);
    void transition(String id, String status, java.time.LocalDate assessedOn);
    List<AssessmentMaterial> materials(String id);
    void addMaterial(AssessmentMaterial material, byte[] bytes);
    void removeMaterial(String submissionId, String materialId);
    byte[] file(String submissionId, String materialId);
    List<AssessmentReview> reviews(String id);
    void review(String id, String actor, String role, String action, String opinion, AssessmentReviewDetails details);
}
