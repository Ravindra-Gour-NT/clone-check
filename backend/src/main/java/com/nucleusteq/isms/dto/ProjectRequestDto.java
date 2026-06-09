package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ProjectRequestDto {

    @NotNull(message = "Organization Id is required")
    private Long organizationId;

    @NotNull(message = "Template Id is required")
    private Long templateId;

    @NotBlank(message = "Project name is required")
    @Size(max = 255, message = "Project name cannot exceed 255 characters")
    private String name;

    @NotBlank(message = "Status is required")
    @Pattern(
            regexp = "ACTIVE|INACTIVE",
            message = "Invalid project status"
    )
    private String status;

    @NotNull(message = "Created By User Id is required")
    private Long createdByUserId;
}