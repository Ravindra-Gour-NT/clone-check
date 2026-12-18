package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ControlDTO {
    private Long id;
    private String controlCode;
    private String controlStatement;
    private String controlDefinition;
    private String controlPurpose;
    private String keyComponents;
    private String implementation;
    private String faq;
    private String checklist;
    private String pitfalls;
    private String evidenceExamples;
    private String relationshipToOtherControls;
    private Boolean isActive;
    private String status;
    private String statusReason;
    private Long policyId;
    private String policyName;
    private Long trustServicesCriteriaId;
    private String trustServicesCriteriaName;
    private Long controlFamilyId;
    private String controlFamilyName;
    private Long assignedToUserId;
    private String assignedToUserName;
    private Long createdByUserId;
    private Long createdByOrganizationId;
    private Long organizationId;
    private Long sourceControlId;
    private List<String> projectNames;
    private List<ControlDepartmentAssignmentDto> departmentAssignments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<ControlEvidenceDTO> evidencePoints;
    /** Number of evidence points (for list views; avoids loading full evidence list). */
    private Integer evidencePointCount;
    /** Number of evidence points that have a file attached (attachmentFileKey non-null and non-empty). */
    private Integer evidencePointsWithFileCount;
}
