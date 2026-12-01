package com.group13.postgraduate.modules.m1.model.dto;

import jakarta.validation.constraints.*;

public record SupervisorDecisionRequest(@NotNull Boolean approved, @Size(max=1000) String opinion) {}
