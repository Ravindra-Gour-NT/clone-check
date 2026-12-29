package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectEvidenceFileDto {
    private Long id;
    private String fileName;
    private String contentType;
    private String comment;
    private OffsetDateTime createdAt;
    /** "ADMIN" for project_control_evidence_files, "WORKFLOW" for submitted workflow evidence. */
    private String source;
}
