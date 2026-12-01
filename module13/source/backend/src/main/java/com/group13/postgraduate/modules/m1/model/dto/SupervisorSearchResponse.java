package com.group13.postgraduate.modules.m1.model.dto;

import java.util.List;

public record SupervisorSearchResponse(List<SupervisorSummary> items, long total, int page, int pageSize) {}
