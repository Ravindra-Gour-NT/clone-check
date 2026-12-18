package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlDepartmentAssignmentDto {
    private String projectName;
    private String organizationName;
    private String departmentName;
}
