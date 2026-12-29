package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectEvidenceProjectOptionDto {
    private Long projectId;
    private String projectName;
    private Long projectControlId;
    private String currentStatus;
    private boolean locked;
}
