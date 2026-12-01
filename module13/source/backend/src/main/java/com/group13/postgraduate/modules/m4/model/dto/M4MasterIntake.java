package com.group13.postgraduate.modules.m4.model.dto;

import com.group13.postgraduate.modules.m4.model.dto.M4NominationRequests.Category;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

public record M4MasterIntake(@NotNull @Min(1) Long catalogEntryId, @NotNull Category category,
        @NotBlank @Size(max=64) String sourceApplicationNo, @NotBlank @Size(max=32) String candidateId,
        LocalDateTime retestConfirmedAt, @NotNull @Min(1) Integer materialVersion,
        @NotBlank @Size(max=255) String materialRef,
        @Size(max=3) List<@NotNull @Valid SubmittedMaterial> submittedMaterials) {

    public enum MaterialType { RETEST_APPLICATION, IDENTITY_PROOF, ENROLLMENT_PROOF }

    public record SubmittedMaterial(@NotNull MaterialType type, @Size(max=255) String description) {}
}
