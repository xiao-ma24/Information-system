package com.group13.postgraduate.modules.m1.model.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.*;
import com.group13.postgraduate.common.api.ApiException;
import org.springframework.http.HttpStatus;

public record AcademicSubmissionRequest(
        @NotBlank @Pattern(regexp="ACTIVITY|JOURNAL_PAPER|CONFERENCE_PAPER") String category,
        @NotBlank @Size(max=300) String title,
        @NotNull @PastOrPresent LocalDate occurredOn,
        @NotBlank @Size(max=10000) String summary,
        @Pattern(regexp="LECTURE|CONFERENCE|SEMINAR|COMPETITION|OTHER") String activityType,
        @Pattern(regexp="ATTENDEE|PRESENTER|ORGANIZER") String participationRole,
        @Pattern(regexp="ZH|EN|OTHER|UNKNOWN") String languageCode,
        @Size(max=300) String venue,
        @Size(max=1000) String authors,
        @Pattern(regexp="ACCEPTED|PUBLISHED") String publicationStatus,
        @Size(max=200) String doi) {
    public void validateCategory() {
        if (category.equals("ACTIVITY")) {
            if (blank(activityType) || blank(participationRole) || blank(languageCode)) invalid("请选择活动类型、参与方式和语言");
        } else if (blank(venue) || blank(authors) || blank(publicationStatus)) {
            invalid("请填写期刊或会议名称、作者和发表状态");
        }
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static void invalid(String text) { throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", text); }
}
