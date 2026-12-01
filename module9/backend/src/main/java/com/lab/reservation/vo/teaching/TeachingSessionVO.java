package com.lab.reservation.vo.teaching;

import lombok.Data;

@Data
public class TeachingSessionVO {
    private Long id;
    private Long courseId;
    private String courseCode;
    private String courseName;
    private String semester;
    private Long teacherId;
    private String teacherName;
    private Integer weekNo;
    private String batchNo;

    private Long reservationId;
    private Long labId;
    private String labName;
    private Long equipmentId;
    private String equipmentName;
    private String date;
    private String startTime;
    private String endTime;
    private String purpose;
    private Integer participants;
    private String remark;
    private String reservationStatus;
    private String rescheduleStatus;
    private String createdAt;
}
