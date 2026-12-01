package com.group13.postgraduate.modules.m1.model.dto;
import java.util.List;
import com.group13.postgraduate.modules.m1.model.entity.*;

public record AssessmentSubmissionResponse(AssessmentSubmission record, String studentName,
        List<AssessmentMaterial> materials, List<AssessmentReview> reviews, AssessmentSubmission proposal) {}
