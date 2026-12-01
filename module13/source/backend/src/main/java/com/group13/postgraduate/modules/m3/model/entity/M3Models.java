package com.group13.postgraduate.modules.m3.model.entity;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

/** M3办理事实；外部学籍、奖项结果、付款只保存来源引用。 */
public final class M3Models {
    private M3Models() {}

    public record Student(String studentId, String studentName, String unitId, String batchId) {}

    public record Scope(String unitId, String batchId) {}

    public record Teacher(String teacherId, String teacherName) {}

    public record Application(
            String id,
            String studentId,
            String unitId,
            String batchId,
            String category,
            String project,
            String period,
            String ruleRef,
            String statement,
            String status,
            String resultRef,
            boolean testData,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {}

    public record Material(
            String id, String applicationId, String fileName, String mediaType, int fileSize) {}

    public record Review(
            String id,
            String applicationId,
            String actorId,
            String actorRole,
            String action,
            String opinion,
            String evidenceRef,
            String snapshotJson,
            LocalDateTime createdAt) {}

    public record Publicity(
            String id,
            String period,
            String stage,
            LocalDate startsOn,
            LocalDate endsOn,
            int requiredDays,
            String calendarRef,
            String noticeRef,
            boolean closed,
            String closureRef,
            String actorId) {}

    public record CaseView(
            Application record,
            String studentName,
            List<Material> materials,
            List<Review> reviews,
            List<Publicity> publicities,
            List<Handover> handovers) {}

    public record Handover(
            String id,
            String resourceType,
            String recipient,
            String channel,
            String evidenceRef,
            String actorId,
            LocalDateTime createdAt) {}

    public record Grant(
            String id,
            String studentId,
            String unitId,
            String batchId,
            String period,
            LocalDate startsOn,
            LocalDate endsOn,
            BigDecimal amount,
            String eligibility,
            String evidenceRef,
            String reason,
            String status,
            int revision,
            boolean testData) {}

    public record Job(
            String id,
            String kind,
            String title,
            String ownerId,
            String unitId,
            String batchId,
            LocalDate startsOn,
            LocalDate endsOn,
            int capacity,
            String requirements,
            String sourceRef,
            boolean open,
            boolean testData) {}

    public record Appointment(
            String id,
            String jobId,
            String studentId,
            String unitId,
            String batchId,
            int attemptNo,
            String statement,
            String status,
            String decisionOpinion,
            String decisionRef,
            String decisionActor) {}

    public record Assessment(
            String id,
            String appointmentId,
            String period,
            LocalDate startsOn,
            LocalDate endsOn,
            boolean passed,
            String opinion,
            String evidenceRef,
            String actorId) {}

    public record Allowance(
            String id,
            String assessmentId,
            BigDecimal amount,
            String evidenceRef,
            String status,
            String actorId) {}

    public record Program(
            String id,
            String title,
            String unitId,
            String batchId,
            String period,
            String requirements,
            String missingRules,
            String sourceRef,
            boolean testData) {}

    public record OtherResult(
            String id,
            String programId,
            String studentId,
            String result,
            String sourceRef,
            boolean testData) {}

    public record Payment(
            String id,
            String resourceType,
            String resourceId,
            String basisRef,
            String receiptRef,
            BigDecimal amount,
            LocalDate paidOn,
            String sourceRef,
            String actorId,
            boolean testData) {}

    public record AppointmentView(
            Appointment record,
            JobView job,
            String studentName,
            boolean canApprove,
            List<Assessment> assessments,
            List<Allowance> allowances) {}

    public record JobView(
            String id,
            String kind,
            String title,
            String ownerId,
            String unitId,
            String batchId,
            LocalDate startsOn,
            LocalDate endsOn,
            int capacity,
            String requirements,
            String sourceRef,
            boolean open,
            boolean testData,
            String responsibleTeacherName,
            boolean teacherAssigned) {
        public static JobView of(Job j, Teacher teacher) {
            return new JobView(
                    j.id(),
                    j.kind(),
                    j.title(),
                    j.ownerId(),
                    j.unitId(),
                    j.batchId(),
                    j.startsOn(),
                    j.endsOn(),
                    j.capacity(),
                    j.requirements(),
                    j.sourceRef(),
                    j.open(),
                    j.testData(),
                    teacher == null ? "" : teacher.teacherName(),
                    teacher != null);
        }
    }
}
