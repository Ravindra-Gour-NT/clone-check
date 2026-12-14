package com.nucleusteq.isms.dto.workflow;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for submitting evidence against a ProjectControl.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceSubmitRequest {

    @Size(max = 1000, message = "Comment must not exceed 1000 characters")
    private String comment;
}
