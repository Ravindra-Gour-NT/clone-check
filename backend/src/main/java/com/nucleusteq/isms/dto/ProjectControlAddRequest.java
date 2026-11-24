package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProjectControlAddRequest {

    @NotNull(message = "Control ID is required")
    private Long controlId;

    @NotBlank(message = "Reason is required")
    @Size(max = 2000, message = "Reason cannot exceed 2000 characters")
    private String reason;
}
