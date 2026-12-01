package com.lab.reservation.dto.teaching;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.util.List;

public class TeachingDTO {
    @Data
    public static class Cancellation {
        @NotBlank @Size(max = 500)
        private String reason;
    }


    @Data
    public static class CourseCreate {
        @NotBlank
        @Size(max = 50)
        private String courseCode;

        @NotBlank
        @Size(max = 100)
        private String courseName;

        @Min(1)
        private Long teacherId;

        @NotBlank
        @Size(max = 30)
        private String semester;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class CourseUpdate {
        @NotBlank
        @Size(max = 50)
        private String courseCode;

        @NotBlank
        @Size(max = 100)
        private String courseName;

        @Min(1)
        private Long teacherId;

        @NotBlank
        @Size(max = 30)
        private String semester;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class CourseQuery {
        private String semester;
        private String status;
        private String keyword;
        private Long teacherId;
        private int page = 1;
        private int size = 10;
    }

    @Data
    public static class SessionCreate {
        @NotNull
        @Min(1)
        private Long labId;

        @Min(1)
        private Long equipmentId;

        @NotBlank
        private String date;

        @NotBlank
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String startTime;

        @NotBlank
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String endTime;

        @NotNull
        @Min(1)
        @Max(60)
        private Integer weekNo;

        @Min(1)
        private Integer participants;

        @Size(max = 500)
        private String purpose;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class SessionBatchCreate {
        private List<SessionCreate> sessions;
    }

    @Data
    public static class SessionQuery {
        private Long courseId;
        private String semester;
        private Integer weekNo;
        private String dateFrom;
        private String dateTo;
        private String status;
        private int page = 1;
        private int size = 10;
    }
}
