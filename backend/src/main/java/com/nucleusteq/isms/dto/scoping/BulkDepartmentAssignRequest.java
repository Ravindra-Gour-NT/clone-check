package com.nucleusteq.isms.dto.scoping;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * Request DTO to assign one or more project controls to one or more departments (Option B).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkDepartmentAssignRequest {

    @NotEmpty(message = "At least one project control ID is required")
    private List<Long> projectControlIds;

    private Long departmentId;

    private List<Long> departmentIds;

    private LocalDate dueDate;
}
