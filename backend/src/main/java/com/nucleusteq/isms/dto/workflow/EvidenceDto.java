package com.nucleusteq.isms.dto.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Response DTO for an uploaded Evidence record.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceDto {

    private Long id;
    private Long projectControlId;
    private Long evidencePointId;
    private String evidenceType;
    private String evidencePointDescription;
    private String fileUrl;
    private String fileName;
    private String description;
    private String contentType;
    private Long uploadedByUserId;
    private String uploadedByUserName;
    private OffsetDateTime uploadedAt;
}
