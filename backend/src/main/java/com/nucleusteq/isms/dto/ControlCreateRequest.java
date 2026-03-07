package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlCreateRequest {
    private String controlCode;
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
    private Boolean isActive = true;
    private Long policyId;
    private Long trustServicesCriteriaId;
    private Long controlFamilyId;
    private List<ControlEvidenceItemRequest> evidencePoints;
}
