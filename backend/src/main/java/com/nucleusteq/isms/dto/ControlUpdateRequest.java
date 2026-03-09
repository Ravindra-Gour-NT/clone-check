package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlUpdateRequest {
    private String controlObjective;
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
    private Long policyId;
    private Long trustServicesCriteriaId;
    private Long controlFamilyId;
    private List<ControlEvidenceItemRequest> evidencePoints;
    /** Reason for edit (required when updating a control). */
    @NotBlank(message = "Reason for edit is required")
    private String reasonForChange;
}
