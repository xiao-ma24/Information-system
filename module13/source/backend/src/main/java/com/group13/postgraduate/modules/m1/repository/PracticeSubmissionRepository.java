package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import java.util.function.Function;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.model.dto.PracticeSubmissionRequest;

public interface PracticeSubmissionRepository {
    List<PracticeSubmission> list(List<String> studentIds);
    Optional<PracticeSubmission> find(String id);
    PracticeSubmission create(StudentReference student, PracticeSubmissionRequest input);
    <T> T locked(String id, Function<PracticeSubmission,T> action);
    void update(String id, PracticeSubmissionRequest input);
    void delete(String id);
    void transition(String id, String status);
    List<PracticeMaterial> materials(String id);
    void addMaterial(PracticeMaterial material, byte[] bytes);
    void removeMaterial(String submissionId, String materialId);
    byte[] file(String submissionId, String materialId);
    List<PracticeReview> reviews(String id);
    void review(String id, String actor, String role, String action, String opinion);
}
