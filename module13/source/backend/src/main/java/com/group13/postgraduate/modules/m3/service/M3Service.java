package com.group13.postgraduate.modules.m3.service;

import com.group13.postgraduate.modules.m3.model.dto.M3Requests.*;
import com.group13.postgraduate.modules.m3.model.entity.M3Models.*;

import org.springframework.web.multipart.MultipartFile;

import java.util.*;

public interface M3Service {
    record Download(Material metadata, byte[] bytes) {}

    Map<String, Object> context();

    List<Application> applications(String category);

    CaseView application(String id);

    CaseView createApplication(ApplicationInput input);

    CaseView updateApplication(String id, ApplicationInput input);

    void deleteApplication(String id);

    CaseView submit(String id);

    CaseView decide(String id, Decision input);

    Material upload(String id, MultipartFile file);

    void removeMaterial(String id, String materialId);

    Download download(String id, String materialId);

    Publicity publicity(PublicityInput input);

    Publicity closePublicity(String id, PublicityClosure input);

    CaseView confirm(String id, Confirmation input);

    Handover handover(HandoverInput input);

    List<Grant> grants();

    Grant grant(String id, GrantInput input);

    Grant confirmGrant(String id);

    Map<String, Object> grantDetail(String id);

    List<JobView> jobs();

    JobView job(JobInput input);

    JobView jobState(String id, JobState input);

    JobView jobTeacher(String id, JobTeacher input);

    List<AppointmentView> appointments();

    AppointmentView apply(String jobId, JobApplication input);

    AppointmentView hire(String id, Decision input);

    AppointmentView withdrawAppointment(String id);

    Assessment assess(String id, AssessmentInput input);

    Allowance allowance(String assessmentId, AllowanceInput input);

    Map<String, Object> other();

    Program program(ProgramInput input);

    OtherResult otherResult(String id, OtherResultInput input);

    List<Payment> payments(String type, String id);

    Payment payment(PaymentInput input);

    Map<String, Object> handoverDetail(String type, String id);
}
