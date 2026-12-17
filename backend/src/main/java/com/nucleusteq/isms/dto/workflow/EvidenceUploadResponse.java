package com.nucleusteq.isms.dto.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of uploading a persisted evidence draft.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceUploadResponse {

    private Long evidenceId;
    private Long evidencePointId;
    private String evidenceType;
    private String fileUrl;
    private String fileName;
    private long sizeBytes;
}
