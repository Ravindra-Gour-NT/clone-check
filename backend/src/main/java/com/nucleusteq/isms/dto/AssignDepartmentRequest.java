package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AssignDepartmentRequest {

    @NotNull(message = "Department ID is required")
    private Long departmentId;

    @NotNull(message = "Organization ID is required")
    private Long organizationId;
}