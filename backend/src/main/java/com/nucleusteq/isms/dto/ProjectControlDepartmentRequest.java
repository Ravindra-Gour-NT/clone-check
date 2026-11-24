package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProjectControlDepartmentRequest {

    @NotNull(message = "Department ID is required")
    private Long departmentId;
}
