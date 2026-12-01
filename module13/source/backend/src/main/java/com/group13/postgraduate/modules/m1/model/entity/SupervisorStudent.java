package com.group13.postgraduate.modules.m1.model.entity;

/** 导师申请所需的最小学生资料，不含账号、密码和私人档案。 */
public record SupervisorStudent(String studentId, String name, String department, String major,
        String unitId, String batchId) {}
