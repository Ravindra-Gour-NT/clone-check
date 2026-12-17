package com.nucleusteq.isms.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.nucleusteq.isms.dto.project.ProjectResponse;
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationOnboardingResponse {

    private ProjectResponse allottedProject;
    private String message;
    private OrganizationInfo organization;
    private AddressInfo address;
    private ContactInfo contact;
    private AdminInfo admin;

    // Organization Details
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrganizationInfo {
        private Long id;
        private String name;
        private String planType;
        private String status;
        private OffsetDateTime createdAt;
        private OffsetDateTime updatedAt;
    }

    // Organization Address
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddressInfo {
        private Long id;
        private String addressLine;
        private String city;
        private String state;
        private String country;
        private String zipPinCode;
    }

    // Point of Contact
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContactInfo {
        private Long id;
        private String name;
        private String email;
        private String phone;
    }
    
    // Organization Admin
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminInfo {
        private Long userId;
        private String firstName;
        private String lastName;
        private String email;
        private String role;
        private Boolean isActive;
    }
}