package com.nucleusteq.isms.dto.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of uploading an evidence file. Pass {@code fileUrl} and {@code fileName} to
 * {@code submit-evidence} to attach the file to the submission.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceUploadResponse {

    private String fileUrl;
    private String fileName;
    private long sizeBytes;
}
