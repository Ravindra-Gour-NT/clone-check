package com.nucleusteq.isms.dto.scoping;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * Request DTO to bulk-assign multiple project controls to a department.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkDepartmentAssignRequest {

    @NotEmpty(message = "At least one project control ID is required")
    private List<Long> projectControlIds;

    @NotNull(message = "Department ID is required")
    private Long departmentId;

    private LocalDate dueDate;
}
