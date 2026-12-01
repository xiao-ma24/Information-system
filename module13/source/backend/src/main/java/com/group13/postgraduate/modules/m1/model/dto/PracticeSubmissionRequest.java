package com.group13.postgraduate.modules.m1.model.dto;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.group13.postgraduate.common.api.ApiException;
import org.springframework.http.HttpStatus;

public record PracticeSubmissionRequest(
        @NotBlank @Size(max=300) String title,
        @NotBlank @Size(max=10000) String summary,
        @NotNull @Size(min=1,max=20) List<@NotNull @Valid Segment> segments) {
    public record Segment(@NotBlank @Size(max=200) String organization,
            @NotBlank @Size(max=100) String position,
            @NotNull LocalDate startDate, @NotNull LocalDate endDate,
            @NotBlank @Size(max=2000) String workContent) {}
    public void validateDates() {
        var today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        var sorted = segments.stream().sorted(Comparator.comparing(Segment::startDate)).toList();
        LocalDate previousEnd = null;
        for (var segment : sorted) {
            if (segment.startDate().isAfter(segment.endDate()) || segment.endDate().isAfter(today))
                invalid("实践开始日期不能晚于结束日期，结束日期不能晚于今天");
            if (previousEnd != null && !segment.startDate().isAfter(previousEnd))
                invalid("各段实践日期不能重叠，请核对起止日期");
            previousEnd = segment.endDate();
        }
    }
    public long totalDays() {
        return segments.stream().mapToLong(s -> ChronoUnit.DAYS.between(s.startDate(),s.endDate())+1).sum();
    }
    private void invalid(String message) {
        throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_PRACTICE",message);
    }
}
