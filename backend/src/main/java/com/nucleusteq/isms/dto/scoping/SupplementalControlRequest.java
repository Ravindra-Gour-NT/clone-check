package com.nucleusteq.isms.dto.scoping;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Request DTO to add a supplemental control from controls_library to an existing project.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupplementalControlRequest {

    @NotNull(message = "Control library ID is required")
    private Long controlLibraryId;

    private Long departmentId;

    private LocalDate dueDate;

    @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL", message = "Priority must be one of: LOW, MEDIUM, HIGH, CRITICAL")
    private String priority;
}
