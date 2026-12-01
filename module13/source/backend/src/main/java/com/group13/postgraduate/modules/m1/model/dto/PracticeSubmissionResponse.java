package com.group13.postgraduate.modules.m1.model.dto;

import java.util.List;
import com.group13.postgraduate.modules.m1.model.entity.*;

public record PracticeSubmissionResponse(PracticeSubmission record, String studentName,
        List<PracticeMaterial> materials, List<PracticeReview> reviews) {
    @com.fasterxml.jackson.annotation.JsonProperty
    public long totalDays() { return record.content().totalDays(); }
}
