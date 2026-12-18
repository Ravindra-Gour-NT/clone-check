package com.nucleusteq.isms.validation;

import com.nucleusteq.isms.dto.OrganizationOnboardingRequest;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;


@Component
@RequiredArgsConstructor
public class OrganizationOnboardingValidation {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    public void validate(OrganizationOnboardingRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Onboarding request cannot be null"
            );
        }

        validateOrganization(request);
        validateAdmin(request);
        validateInitialProject(request);
    }

    private void validateOrganization(
            OrganizationOnboardingRequest request) {

        if (request.getOrganization() == null) {
            throw new IllegalArgumentException(
                    "Organization details are required"
            );
        }

        String organizationName =
                request.getOrganization().getName();

        if (!StringUtils.hasText(organizationName)) {
            throw new IllegalArgumentException(
                    "Organization name is required"
            );
        }

        String normalizedName = organizationName.trim();

        if (organizationRepository.existsByName(normalizedName)) {
            throw new DuplicateResourceException(
                    "Organization name already exists"
            );
        }
    }

    private void validateAdmin(
            OrganizationOnboardingRequest request) {

        if (request.getAdmin() == null) {
            throw new IllegalArgumentException(
                    "Admin details are required"
            );
        }

        String adminEmail = request.getAdmin().getEmail();

        if (!StringUtils.hasText(adminEmail)) {
            throw new IllegalArgumentException(
                    "Admin email is required"
            );
        }

        String normalizedEmail =
                adminEmail.trim().toLowerCase(
                        java.util.Locale.ROOT
                );

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException(
                    "Admin email is already registered"
            );
        }
    }

    private void validateInitialProject(OrganizationOnboardingRequest request) {
        if (request.getInitialProject() == null) {
            return; // Optional during onboarding
        }
        if (request.getInitialProject().getTemplateId() == null) {
            throw new IllegalArgumentException(
                    "Template ID is required when assigning an initial project"
            );
        }
        if (!StringUtils.hasText(request.getInitialProject().getName())) {
            throw new IllegalArgumentException(
                    "Project name is required when assigning an initial project"
            );
        }
    }
}