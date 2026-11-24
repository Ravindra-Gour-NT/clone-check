package com.nucleusteq.isms.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ProjectControlResponseDto {

    private Long id;
    private Long controlId;
    private String controlCode;
    private String controlStatement;
    private String currentStatus;
    private Boolean isDisabled;
    private String disableReason;
    private String scopeReason;
    private Long assignedDepartmentId;
    private String assignedDepartmentName;
}
