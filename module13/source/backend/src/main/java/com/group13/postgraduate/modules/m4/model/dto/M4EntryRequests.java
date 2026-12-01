package com.group13.postgraduate.modules.m4.model.dto;

import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Level;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public final class M4EntryRequests {
    private M4EntryRequests() {}

    public enum Confirmation { CONFIRMED, REVOKED }
    public enum PreliminaryResult { PASSED, FAILED }

    public record OfficialResult(@NotNull Level level, @NotNull @Min(1) Long nominationId,
            @NotBlank @Size(max = 64) String sourceAdmissionNo, @NotBlank @Size(max = 64) String listBatchNo,
            @NotNull @Min(1) Integer version, @NotNull Confirmation status,
            @NotBlank @Size(max = 100) String candidateName, @Size(max = 64) String noticeNo,
            @NotBlank @Size(max = 255) String sourceRef, @NotNull LocalDateTime sourceConfirmedAt) {}

    public record Arrival(@NotNull @Min(1) Long admissionId, @NotNull @Min(0) Integer expectedVerificationVersion) {}

    public record Preliminary(@NotNull @Min(1) Long admissionId,
            @NotNull @Min(0) Integer expectedVerificationVersion,
            @NotNull Boolean identityMatches, @NotNull Boolean noticeMatches,
            @NotNull PreliminaryResult result, @NotBlank @Size(max = 255) String evidence,
            @Size(max = 255) String reason) {}

    public record OnlineCode(@NotNull @Size(min = 6, max = 6) String code) {}
}
