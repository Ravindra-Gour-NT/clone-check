package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TrustServicesCriteriaRequest {

    @NotNull(message = "Policy ID is required")
    @Positive(message = "Policy ID must be a positive number")
    private Long policyId;

    @NotBlank(message = "Name is required")
    @Size(max = 150, message = "Name must not exceed 150 characters")
    private String name;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    private String status;

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}