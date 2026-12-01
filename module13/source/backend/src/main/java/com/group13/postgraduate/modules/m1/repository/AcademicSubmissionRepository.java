package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import java.util.function.Function;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.model.dto.AcademicSubmissionRequest;

public interface AcademicSubmissionRepository {
    List<AcademicSubmission> list(List<String> studentIds);
    Optional<AcademicSubmission> find(String id);
    AcademicSubmission create(StudentReference student, AcademicSubmissionRequest input);
    <T> T locked(String id, Function<AcademicSubmission,T> action);
    void update(String id, AcademicSubmissionRequest input);
    void delete(String id);
    void transition(String id, String status, boolean recognized);
    List<AcademicMaterial> materials(String id);
    void addMaterial(AcademicMaterial material, byte[] bytes);
    void removeMaterial(String submissionId, String materialId);
    byte[] file(String submissionId, String materialId);
    List<AcademicReview> reviews(String id);
    void review(String id, String actor, String role, String action, String opinion);
}
