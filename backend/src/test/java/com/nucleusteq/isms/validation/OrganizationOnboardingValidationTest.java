package com.nucleusteq.isms.validation;

import com.nucleusteq.isms.dto.OrganizationOnboardingRequest;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationOnboardingValidationTest {

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private OrganizationOnboardingValidation validation;

    private OrganizationOnboardingRequest request;

    @BeforeEach
    void setUp() {
        request = new OrganizationOnboardingRequest();

        OrganizationOnboardingRequest.OrganizationDetails organization =
                new OrganizationOnboardingRequest.OrganizationDetails();
        organization.setName("Test Organization");

        OrganizationOnboardingRequest.AdminDetails admin =
                new OrganizationOnboardingRequest.AdminDetails();
        admin.setEmail("admin@example.com");

        request.setOrganization(organization);
        request.setAdmin(admin);
    }

    @Test
    void validate_validRequest_doesNotThrow() {
        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);
        when(userRepository.existsByEmail("admin@example.com"))
                .thenReturn(false);

        assertDoesNotThrow(() -> validation.validate(request));

        verify(organizationRepository).existsByName("Test Organization");
        verify(userRepository).existsByEmail("admin@example.com");
    }

    @Test
    void validate_nullRequest_throwsException() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validation.validate(null)
        );

        assertEquals("Onboarding request cannot be null",
                exception.getMessage());
    }

    @Test
    void validate_missingOrganization_throwsException() {
        request.setOrganization(null);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validation.validate(request)
        );

        assertEquals("Organization details are required",
                exception.getMessage());

        verify(userRepository, never()).existsByEmail(
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void validate_blankOrganizationName_throwsException() {
        request.getOrganization().setName("   ");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validation.validate(request)
        );

        assertEquals("Organization name is required",
                exception.getMessage());
    }

    @Test
    void validate_duplicateOrganizationName_throwsException() {
        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> validation.validate(request)
        );

        assertEquals("Organization name already exists",
                exception.getMessage());

        verify(userRepository, never()).existsByEmail(
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void validate_missingAdmin_throwsException() {
        request.setAdmin(null);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validation.validate(request)
        );

        assertEquals("Admin details are required",
                exception.getMessage());
    }

    @Test
    void validate_blankAdminEmail_throwsException() {
        request.getAdmin().setEmail(" ");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validation.validate(request)
        );

        assertEquals("Admin email is required",
                exception.getMessage());
    }

    @Test
    void validate_duplicateAdminEmail_throwsException() {
        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);
        when(userRepository.existsByEmail("admin@example.com"))
                .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> validation.validate(request)
        );

        assertEquals("Admin email is already registered",
                exception.getMessage());
    }

    @Test
    void validate_nullOrganizationName_throwsException() {
        request.getOrganization().setName(null);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validation.validate(request)
        );

        assertEquals("Organization name is required", exception.getMessage());
    }

    @Test
    void validate_nullAdminEmail_throwsException() {
        request.getAdmin().setEmail(null);

        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validation.validate(request)
        );

        assertEquals("Admin email is required", exception.getMessage());
    }

    @Test
    void validate_organizationNameWithSpaces_checksTrimmedName() {
        request.getOrganization().setName("  Test Organization  ");

        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);

        when(userRepository.existsByEmail("admin@example.com"))
                .thenReturn(false);

        assertDoesNotThrow(() -> validation.validate(request));

        verify(organizationRepository).existsByName("Test Organization");
    }

    @Test
    void validate_adminEmailWithUppercase_checksNormalizedEmail() {
        request.getAdmin().setEmail("ADMIN@EXAMPLE.COM");

        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);

        when(userRepository.existsByEmail("admin@example.com"))
                .thenReturn(false);

        assertDoesNotThrow(() -> validation.validate(request));

        verify(userRepository).existsByEmail("admin@example.com");
    }

    @Test
    void validate_adminEmailWithSpaces_checksNormalizedEmail() {
        request.getAdmin().setEmail("  admin@example.com  ");

        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);

        when(userRepository.existsByEmail("admin@example.com"))
                .thenReturn(false);

        assertDoesNotThrow(() -> validation.validate(request));

        verify(userRepository).existsByEmail("admin@example.com");
    }

    @Test
    void validate_uniqueOrganizationAndEmail_doesNotThrow() {
        when(organizationRepository.existsByName("Test Organization"))
                .thenReturn(false);

        when(userRepository.existsByEmail("admin@example.com"))
                .thenReturn(false);

        assertDoesNotThrow(() -> validation.validate(request));
    }
}