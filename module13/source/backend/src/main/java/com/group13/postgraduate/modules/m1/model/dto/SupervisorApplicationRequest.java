package com.group13.postgraduate.modules.m1.model.dto;

import jakarta.validation.constraints.*;

public record SupervisorApplicationRequest(@NotBlank @Size(max=80) String teacherId) {}
