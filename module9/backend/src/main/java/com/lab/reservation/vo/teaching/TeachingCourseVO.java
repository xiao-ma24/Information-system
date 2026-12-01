package com.lab.reservation.vo.teaching;

import lombok.Data;

@Data
public class TeachingCourseVO {
    private Long id;
    private String courseCode;
    private String courseName;
    private Long teacherId;
    private String teacherName;
    private String semester;
    private String status;
    private String remark;
    private Long sessionCount;
    private Long activeSessionCount;
    private Long createdBy;
    private String createdAt;
    private String updatedAt;
}
