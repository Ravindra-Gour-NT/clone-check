package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OrganizationRequestDto {

    @NotBlank(message = "Organization name is required")
    @Size(max = 255, message = "Name cannot exceed 255 characters")
    private String name;

    @NotBlank(message = "Plan type is required")
    @Pattern(
            regexp = "STARTER|PRO|ENTERPRISE",
            message = "Invalid plan type"
    )
    private String planType;

    @NotBlank(message = "Status is required")
    @Pattern(
            regexp = "ACTIVE|INACTIVE",
            message = "Invalid status"
    )
    private String status;
}