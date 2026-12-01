package com.group13.postgraduate.modules.m1.model.dto;

public record SupervisorSearchRequest(String keyword, String department, String major, String title,
        int page, int pageSize) {}
