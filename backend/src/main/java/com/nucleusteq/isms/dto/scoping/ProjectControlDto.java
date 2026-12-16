package com.nucleusteq.isms.dto.scoping;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Response DTO representing a single scoped control inside a project.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectControlDto {

    private Long id;
    private Long projectId;
    private String projectName;
    private Long organizationId;

    // Control Library details
    private Long controlLibraryId;
    private String controlCode;
    private String controlName;
    private String framework;
    private String category;
    private String controlDescription;

    // Policy link (nullable)
    private Long policyId;
    private String policyName;

    // Lifecycle state
    private String currentStatus;
    private Boolean isDisabled;
    private String disableReason;
    private LocalDate dueDate;
    private String priority;

    // Assignments (nullable)
    private Long assignedDeptId;
    private String assignedDeptName;
    private Long assignedUserId;
    private String assignedUserName;

    // Metrics & timestamps
    private long evidenceCount;
    private Long draftEvidenceId;
    private String draftEvidenceFileName;
    private long draftEvidenceCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
