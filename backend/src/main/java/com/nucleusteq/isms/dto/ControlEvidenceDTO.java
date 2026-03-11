package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlEvidenceDTO {
    private Long id;
    private Long controlId;
    private String comment;
    private String type;   // "PRIMARY" or "SUPPLEMENTARY"
    private String description;
    private Integer sortOrder;
    private String attachmentFileKey;  // reserved for PDF later
}
