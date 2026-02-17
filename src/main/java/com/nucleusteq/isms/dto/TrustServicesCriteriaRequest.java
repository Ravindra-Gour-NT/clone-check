package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TrustServicesCriteriaRequest {

    @NotNull
    private Long policyId;

    @NotBlank
    private String name;

    private String description;
}