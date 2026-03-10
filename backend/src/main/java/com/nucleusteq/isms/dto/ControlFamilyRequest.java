package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ControlFamilyRequest {

    @NotNull(message = "Policy ID cannot be null")
    private Long policyId;

    @NotNull(message = "Name cannot be null")
    @Size(min = 1, max = 255, message = "Name should be between 1 and 255 characters")
    private String name;

    private String status;

    private String description;

    private String reason;
}