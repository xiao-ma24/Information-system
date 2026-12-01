package com.group13.postgraduate.modules.m1.model.entity;

/** 仅包含可公开展示的导师资料；与账号、教师私人档案及指导关系分开。 */
public record SupervisorProfile(String teacherId, String name, String department, String major,
        String title, String supervisorType, String researchDirections,
        String email, String phone, String office, String introduction) {}
