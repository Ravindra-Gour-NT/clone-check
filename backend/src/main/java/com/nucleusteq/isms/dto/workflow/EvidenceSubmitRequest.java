package com.nucleusteq.isms.dto.workflow;

import jakarta.validation.constraints.NotBlank;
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

    @NotBlank(message = "File URL is required")
    @Size(max = 255, message = "File URL must not exceed 255 characters")
    private String fileUrl;

    @NotBlank(message = "File name is required")
    @Size(max = 255, message = "File name must not exceed 255 characters")
    private String fileName;

    @NotBlank(message = "Evidence description is required")
    @Size(min = 5, max = 2000, message = "Description must be between 5 and 2000 characters")
    private String description;

    @Size(max = 1000, message = "Comment must not exceed 1000 characters")
    private String comment;
}
