package com.nucleusteq.isms.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OrganizationAdminUpdateResponse {

    private String message;
    private OrganizationOnboardingResponse.AdminInfo admin;
}