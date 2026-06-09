package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignProjectRequest {

    @NotNull(message = "Project ID is required")
    private Long projectId;

    @NotNull(message = "Organization ID is required")
    private Long organizationId;
}