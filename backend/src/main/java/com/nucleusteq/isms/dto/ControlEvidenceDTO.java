package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlEvidenceDTO {
    private Long id;
    private Long controlId;
    private String type;   // "PRIMARY" or "SUPPLEMENTARY"
    private String description;
    private Integer sortOrder;
    private String attachmentFileKey;  // latest/primary file key for backward compat
    private OffsetDateTime attachmentCreatedAt;
    /** All attached files for this evidence point (newest first). */
    private List<EvidenceFileItemDTO> attachments;
}
