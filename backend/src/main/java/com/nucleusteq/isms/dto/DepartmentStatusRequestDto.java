package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DepartmentStatusRequestDto {

    @NotNull(message = "Department active status is required")
    private Boolean isActive;
}
