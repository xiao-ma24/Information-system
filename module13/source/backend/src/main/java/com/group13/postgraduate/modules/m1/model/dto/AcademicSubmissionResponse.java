package com.group13.postgraduate.modules.m1.model.dto;

import java.util.List;
import com.group13.postgraduate.modules.m1.model.entity.*;

public record AcademicSubmissionResponse(AcademicSubmission record, String studentName,
        List<AcademicMaterial> materials, List<AcademicReview> reviews) {}
