package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlEvidenceItemRequest {
    private String type;   // "PRIMARY" or "SUPPLEMENTARY"
    private String description;
    private Integer sortOrder;  // optional; defaults to index in list
}
