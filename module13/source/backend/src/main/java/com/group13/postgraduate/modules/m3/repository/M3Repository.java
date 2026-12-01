package com.group13.postgraduate.modules.m3.repository;

import com.group13.postgraduate.modules.m3.model.dto.M3Requests.*;
import com.group13.postgraduate.modules.m3.model.entity.M3Models.*;

import java.util.*;
import java.util.function.Supplier;

public interface M3Repository {
    <T> T transaction(Supplier<T> action);

    List<Application> applications();

    Application application(String id, boolean lock);

    String createApplication(Student student, ApplicationInput input);

    void updateApplication(String id, ApplicationInput input);

    void deleteDraft(String id);

    void transition(String id, String status, String resultRef);

    String review(
            String id,
            String actor,
            String role,
            String action,
            String opinion,
            String evidence,
            String snapshot);

    List<Review> reviews(String id);

    List<Material> materials(String id);

    List<Material> materialHistory(String id);

    void material(Material material, byte[] bytes);

    void removeMaterial(String id, String materialId);

    byte[] file(String id, String materialId);

    List<Publicity> publicities(String applicationId);

    Publicity publicity(String id, boolean lock);

    List<String> publicityMembers(String id);

    String createPublicity(
            PublicityInput input, String stage, String period, String actor, String calendar);

    void publicityMember(String publicityId, String id, String reviewId);

    void closePublicity(String id, String evidence);

    String handover(HandoverInput input, String actor);

    void handoverMember(String handover, String id, String basis, java.math.BigDecimal amount);

    List<Handover> handovers(String resourceId);

    List<Grant> grants();

    Grant grant(String id, boolean lock);

    String createGrant(Student s, GrantInput input);

    void updateGrant(String id, GrantInput input);

    void grantStatus(String id, String status);

    void grantChange(String id, int revision, String snapshot, String actor);

    List<Map<String, Object>> grantHistory(String id);

    List<Job> jobs();

    Job job(String id, boolean lock);

    String createJob(JobInput input, String owner);

    void jobState(String id, boolean open);

    void jobTeacher(String id, String teacherId);

    List<Appointment> appointments();

    List<Appointment> jobAppointments(String jobId);

    Appointment appointment(String id, boolean lock);

    String apply(Job job, Student student, String statement);

    void appointmentDecision(String id, String status, Decision input, String actor);

    void withdrawAppointment(String id);

    List<Assessment> assessments(String appointmentId);

    Assessment assessment(String id);

    String assess(String appointmentId, AssessmentInput input, String actor);

    List<Allowance> allowances(String appointmentId);

    Allowance allowance(String id, boolean lock);

    String allowance(String assessmentId, AllowanceInput input, String actor);

    void allowanceStatus(String id, String status);

    List<Program> programs();

    Program program(String id);

    String program(ProgramInput input);

    List<OtherResult> otherResults();

    String otherResult(String programId, OtherResultInput input, boolean testData);

    List<Payment> payments(String type, String resourceId);

    String payment(PaymentInput input, String actor, String basis, boolean testData);
}
