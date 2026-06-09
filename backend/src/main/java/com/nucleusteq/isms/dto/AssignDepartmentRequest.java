package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignDepartmentRequest {

    @NotNull(message = "Department ID is required")
    private Long departmentId;

    @NotNull(message = "Organization ID is required")
    private Long organizationId;
}