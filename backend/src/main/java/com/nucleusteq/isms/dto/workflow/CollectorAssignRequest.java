package com.nucleusteq.isms.dto.workflow;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Request DTO for a Dept Head to assign an Evidence Collector to a ProjectControl.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollectorAssignRequest {

    @NotNull(message = "Collector user ID is required")
    private Long collectorUserId;

    private LocalDate dueDate;

    @Size(max = 1000, message = "Comment must not exceed 1000 characters")
    private String comment;
}
