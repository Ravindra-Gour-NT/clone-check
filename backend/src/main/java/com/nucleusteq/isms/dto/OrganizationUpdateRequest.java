package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.enums.PlanType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OrganizationUpdateRequest {

    @NotBlank(message = "Organization name is required")
    @Size(max = 255, message = "Organization name cannot exceed 255 characters")
    private String name;

    @NotNull(message = "Plan type is required")
    private PlanType planType;

    @NotNull(message = "Address details are required")
    @Valid
    private OrganizationOnboardingRequest.AddressDetails address;

    @NotNull(message = "Contact details are required")
    @Valid
    private OrganizationOnboardingRequest.ContactDetails contact;
}