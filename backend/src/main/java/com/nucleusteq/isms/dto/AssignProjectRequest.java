package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AssignProjectRequest {

    @NotNull(message = "Project ID is required")
    private Long projectId;

    @NotNull(message = "Organization ID is required")
    private Long organizationId;
}