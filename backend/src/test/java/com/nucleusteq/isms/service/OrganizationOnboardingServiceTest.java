package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.enums.*;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Address;
import com.nucleusteq.isms.model.Contact;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.AddressRepository;
import com.nucleusteq.isms.repository.ContactRepository;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.RoleRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.validation.OrganizationOnboardingValidation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationOnboardingServiceTest {

    @Mock
    private OrganizationOnboardingValidation validation;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private OrganizationDepartmentRepository organizationDepartmentRepository;

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private ContactRepository contactRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private UserRoleMappingRepository userRoleMappingRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private PasswordResetService passwordResetService;

    @InjectMocks
    private OrganizationOnboardingService service;


    // =========================================================
    // 1. ONBOARDING VALIDATION TESTS
    // =========================================================

    @Test
    void onboardOrganization_validationFails_doesNotSaveOrganization() {

        OrganizationOnboardingRequest request =
                new OrganizationOnboardingRequest();

        doThrow(new IllegalArgumentException(
                "Organization details are required"
        )).when(validation).validate(request);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.onboardOrganization(request)
        );

        verify(validation).validate(request);

        verify(organizationRepository, never())
                .save(any(Organization.class));

        verify(roleRepository, never())
                .findByName("ORG_ADMIN");
    }


    @Test
    void onboardOrganization_duplicateName_throwsDuplicateException() {

        OrganizationOnboardingRequest request =
                new OrganizationOnboardingRequest();

        doThrow(new DuplicateResourceException(
                "Organization name already exists"
        )).when(validation).validate(request);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> service.onboardOrganization(request)
        );

        assertEquals(
                "Organization name already exists",
                exception.getMessage()
        );

        verify(organizationRepository, never())
                .save(any(Organization.class));
    }


    @Test
    void onboardOrganization_missingOrgAdminRole_throwsException() {

        OrganizationOnboardingRequest request =
                new OrganizationOnboardingRequest();

        doNothing().when(validation).validate(request);

        when(roleRepository.findByName("ORG_ADMIN"))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.onboardOrganization(request)
        );

        assertEquals(
                "ORG_ADMIN role not found in database",
                exception.getMessage()
        );

        verify(organizationRepository, never())
                .save(any(Organization.class));
    }

    @Test
    void onboardOrganization_assignsExistingGlobalDepartmentsToNewOrganization() {
        Organization organization = Organization.builder()
                .id(42L)
                .name("New Organization")
                .status(Status.ACTIVE)
                .planType(PlanType.STARTER)
                .build();
        Role orgAdminRole = Role.builder()
                .id(1L)
                .name("ORG_ADMIN")
                .build();
        Department globalIt = Department.builder()
                .id(10L)
                .name("IT")
                .build();
        Department globalHr = Department.builder()
                .id(11L)
                .name("HR")
                .build();
        OrganizationOnboardingRequest request = onboardingRequest();

        when(roleRepository.findByName("ORG_ADMIN"))
                .thenReturn(Optional.of(orgAdminRole));
        when(organizationRepository.save(any(Organization.class)))
                .thenReturn(organization);
        when(departmentRepository.findByOrganizationIsNullOrderByNameAsc())
                .thenReturn(List.of(globalHr, globalIt));
        when(addressRepository.save(any(Address.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(contactRepository.save(any(Contact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.encode("AdminPassword123"))
                .thenReturn("encoded-password");
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User admin = invocation.getArgument(0);
                    admin.setUserId(7L);
                    return admin;
                });
        when(organizationDepartmentRepository.saveAll(any()))
                .thenAnswer(invocation -> {
                    List<OrganizationDepartment> mappings = invocation.getArgument(0);
                    assertEquals(2, mappings.size());
                    assertTrue(mappings.stream().allMatch(mapping ->
                            mapping.getOrganization().getId().equals(42L)
                                    && Boolean.TRUE.equals(mapping.getIsActive())
                    ));
                    assertTrue(mappings.stream().anyMatch(mapping ->
                            mapping.getDepartment() == globalIt
                    ));
                    assertTrue(mappings.stream().anyMatch(mapping ->
                            mapping.getDepartment() == globalHr
                    ));
                    return mappings;
                });

        OrganizationOnboardingResponse response =
                service.onboardOrganization(request);

        assertEquals(42L, response.getOrganization().getId());
        assertEquals("ACTIVE", response.getOrganization().getStatus());
        verify(departmentRepository)
                .findByOrganizationIsNullOrderByNameAsc();
        verify(organizationDepartmentRepository).saveAll(any());
    }

    @Test
    void onboardOrganizationWithNoGlobalDepartmentsDoesNotCreateMappings() {
        Organization organization = Organization.builder()
                .id(42L)
                .name("New Organization")
                .status(Status.ACTIVE)
                .planType(PlanType.STARTER)
                .build();
        Role orgAdminRole = Role.builder()
                .id(1L)
                .name("ORG_ADMIN")
                .build();
        OrganizationOnboardingRequest request = onboardingRequest();

        when(roleRepository.findByName("ORG_ADMIN"))
                .thenReturn(Optional.of(orgAdminRole));
        when(organizationRepository.save(any(Organization.class)))
                .thenReturn(organization);
        when(departmentRepository.findByOrganizationIsNullOrderByNameAsc())
                .thenReturn(List.of());
        when(addressRepository.save(any(Address.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(contactRepository.save(any(Contact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.encode("AdminPassword123"))
                .thenReturn("encoded-password");
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User admin = invocation.getArgument(0);
                    admin.setUserId(7L);
                    return admin;
                });

        service.onboardOrganization(request);

        verify(organizationDepartmentRepository, never()).saveAll(any());
    }

    private OrganizationOnboardingRequest onboardingRequest() {
        OrganizationOnboardingRequest request = new OrganizationOnboardingRequest();

        OrganizationOnboardingRequest.OrganizationDetails organization =
                new OrganizationOnboardingRequest.OrganizationDetails();
        organization.setName("New Organization");
        organization.setPlanType(PlanType.STARTER);
        request.setOrganization(organization);

        OrganizationOnboardingRequest.AddressDetails address =
                new OrganizationOnboardingRequest.AddressDetails();
        address.setAddressLine("1 Test Street");
        address.setCity("Test City");
        address.setCountry("Test Country");
        request.setAddress(address);

        OrganizationOnboardingRequest.ContactDetails contact =
                new OrganizationOnboardingRequest.ContactDetails();
        contact.setName("Test Contact");
        contact.setEmail("contact@example.com");
        request.setContact(contact);

        OrganizationOnboardingRequest.AdminDetails admin =
                new OrganizationOnboardingRequest.AdminDetails();
        admin.setFirstName("Test");
        admin.setLastName("Admin");
        admin.setEmail("admin@example.com");
        admin.setPassword("AdminPassword123");
        request.setAdmin(admin);

        return request;
    }


    // =========================================================
    // 2. GET ALL ORGANIZATIONS TESTS
    // =========================================================

    @Test
    void getAllOrganizations_whenOrganizationsExist_returnsList() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .status(Status.ACTIVE)
                .planType(PlanType.STARTER)
                .build();

        when(organizationRepository.findAll())
                .thenReturn(List.of(organization));

        List<OrganizationSummaryResponse> response =
                service.getAllOrganizations();

        assertNotNull(response);
        assertEquals(1, response.size());
        assertEquals(
                "Test Organization",
                response.get(0).getName()
        );
        assertEquals(
                "ACTIVE",
                response.get(0).getStatus()
        );

        verify(organizationRepository).findAll();
    }


    @Test
    void getAllOrganizations_whenNoOrganizationsExist_returnsEmptyList() {

        when(organizationRepository.findAll())
                .thenReturn(Collections.emptyList());

        List<OrganizationSummaryResponse> response =
                service.getAllOrganizations();

        assertNotNull(response);
        assertTrue(response.isEmpty());

        verify(organizationRepository).findAll();
    }


    // =========================================================
    // 3. GET ORGANIZATION BY ID TESTS
    // =========================================================

    @Test
    void getOrganizationById_missingOrganization_throwsException() {

        when(organizationRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.getOrganizationById(999L)
        );

        assertEquals(
                "Organization not found: 999",
                exception.getMessage()
        );
    }


    @Test
    void getOrganizationById_addressMissing_throwsException() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .status(Status.ACTIVE)
                .build();

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(addressRepository.findAll())
                .thenReturn(Collections.emptyList());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.getOrganizationById(1L)
        );

        assertEquals(
                "Address not found for organization: 1",
                exception.getMessage()
        );
    }


    @Test
    void getOrganizationById_contactMissing_throwsException() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .status(Status.ACTIVE)
                .build();

        Address address = Address.builder()
                .id(10L)
                .organization(organization)
                .addressLine("Main Street")
                .city("Indore")
                .country("India")
                .build();

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(addressRepository.findAll())
                .thenReturn(List.of(address));

        when(contactRepository.findAll())
                .thenReturn(Collections.emptyList());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.getOrganizationById(1L)
        );

        assertEquals(
                "Contact not found for organization: 1",
                exception.getMessage()
        );
    }


    @Test
    void getOrganizationById_adminMissing_throwsException() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .status(Status.ACTIVE)
                .build();

        Address address = Address.builder()
                .id(10L)
                .organization(organization)
                .addressLine("Main Street")
                .city("Indore")
                .country("India")
                .build();

        Contact contact = Contact.builder()
                .id(20L)
                .organization(organization)
                .name("Contact Person")
                .email("contact@example.com")
                .build();

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(addressRepository.findAll())
                .thenReturn(List.of(address));

        when(contactRepository.findAll())
                .thenReturn(List.of(contact));

        when(userRepository.findByOrganization_IdAndRole(
                1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.getOrganizationById(1L)
        );

        assertEquals(
                "Organization admin not found for organization: 1",
                exception.getMessage()
        );
    }


    // =========================================================
    // 4. DELETE ORGANIZATION TESTS
    // =========================================================

    @Test
    void deleteOrganization_missingOrganization_throwsException() {

        when(organizationRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.deleteOrganization(999L)
        );

        verify(organizationRepository, never())
                .delete(any(Organization.class));
    }


    @Test
    void deleteOrganization_validOrganization_deletesSuccessfully() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .build();

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        service.deleteOrganization(1L);

        verify(organizationRepository).delete(organization);
    }


    // =========================================================
    // 5. UPDATE ORGANIZATION STATUS TESTS
    // =========================================================

    @Test
    void updateOrganizationStatus_missingOrganization_throwsException() {

        when(organizationRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.updateOrganizationStatus(
                        999L,
                        Status.INACTIVE
                )
        );

        verify(organizationRepository, never())
                .save(any(Organization.class));
    }


    @Test
    void updateOrganizationStatus_validOrganization_updatesStatus() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .status(Status.ACTIVE)
                .planType(PlanType.STARTER)
                .build();

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.updateOrganizationStatus(
                1L,
                Status.INACTIVE
        );

        assertNotNull(response);
        assertEquals(
                Status.INACTIVE,
                organization.getStatus()
        );

        verify(organizationRepository).save(organization);
    }


    // =========================================================
    // 6. UPDATE ORGANIZATION TESTS
    // =========================================================

    @Test
    void updateOrganization_missingOrganization_throwsException() {

        OrganizationUpdateRequest request =
                new OrganizationUpdateRequest();

        when(organizationRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.updateOrganization(999L, request)
        );

        assertEquals(
                "Organization not found: 999",
                exception.getMessage()
        );

        verify(organizationRepository, never())
                .save(any(Organization.class));
    }


    @Test
    void updateOrganization_duplicateName_throwsException() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Old Organization")
                .build();

        OrganizationUpdateRequest request =
                new OrganizationUpdateRequest();

        request.setName("Existing Organization");

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.existsByNameIgnoreCaseAndIdNot(
                "Existing Organization", 1L))
                .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> service.updateOrganization(1L, request)
        );

        assertEquals(
                "Another organization already uses this name",
                exception.getMessage()
        );

        verify(organizationRepository, never())
                .save(any(Organization.class));
    }


    @Test
    void updateOrganization_addressMissing_throwsException() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Old Organization")
                .build();

        OrganizationUpdateRequest request =
                new OrganizationUpdateRequest();

        request.setName("Updated Organization");

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(organizationRepository.existsByNameIgnoreCaseAndIdNot(
                "Updated Organization", 1L))
                .thenReturn(false);

        when(organizationRepository.save(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(addressRepository.findAll())
                .thenReturn(Collections.emptyList());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.updateOrganization(1L, request)
        );

        assertEquals(
                "Organization address not found",
                exception.getMessage()
        );
    }


    // =========================================================
    // 7. UPDATE ORGANIZATION ADMIN TESTS
    // =========================================================

    @Test
    void updateOrganizationAdmin_organizationMissing_throwsException() {

        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();

        when(organizationRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.updateOrganizationAdmin(999L, request)
        );

        assertEquals(
                "Organization not found with ID: 999",
                exception.getMessage()
        );

        verify(userRepository, never())
                .save(any(User.class));
    }


    @Test
    void updateOrganizationAdmin_adminMissing_throwsException() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .build();

        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(userRepository.findByOrganization_IdAndRole(
                1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> service.updateOrganizationAdmin(1L, request)
        );

        assertEquals(
                "Org Admin not found for organization ID: 1",
                exception.getMessage()
        );

        verify(userRepository, never())
                .save(any(User.class));
    }


    @Test
    void updateOrganizationAdmin_duplicateEmail_throwsException() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .build();

        User admin = User.builder()
                .userId(100L)
                .firstName("Test")
                .lastName("Admin")
                .email("admin@example.com")
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .build();

        User anotherUser = User.builder()
                .userId(200L)
                .email("other@example.com")
                .build();

        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();

        request.setFirstName("Updated");
        request.setLastName("Admin");
        request.setEmail("other@example.com");

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(userRepository.findByOrganization_IdAndRole(
                1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.of(admin));

        when(userRepository.findByEmail("other@example.com"))
                .thenReturn(Optional.of(anotherUser));

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> service.updateOrganizationAdmin(1L, request)
        );

        assertEquals(
                "Email is already registered: other@example.com",
                exception.getMessage()
        );

        verify(userRepository, never())
                .save(any(User.class));
    }


    @Test
    void updateOrganizationAdmin_blankPassword_keepsExistingPassword() {

        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .build();

        User admin = User.builder()
                .userId(100L)
                .firstName("Test")
                .lastName("Admin")
                .email("admin@example.com")
                .password("existing-encoded-password")
                .isActive(true)
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .build();
        organization.setStatus(Status.ACTIVE);

        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();

        request.setFirstName("Updated");
        request.setLastName("Admin");
        request.setEmail("admin@example.com");
        request.setPassword(" ");

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));

        when(userRepository.findByOrganization_IdAndRole(
                1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.of(admin));

        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(admin));

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OrganizationAdminUpdateResponse response =
                service.updateOrganizationAdmin(1L, request);

        assertNotNull(response);

        assertEquals(
                "Organization Admin updated successfully",
                response.getMessage()
        );

        assertEquals(
                "existing-encoded-password",
                admin.getPassword()
        );

        verify(passwordEncoder, never()).encode(any());
        verify(userRepository).save(admin);
        verifyNoInteractions(passwordResetService);
    }

    @Test
    void updateOrganizationAdmin_emailChanged_resetsCredentialAndSendsSetupLink() {
        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .build();
        User admin = User.builder()
                .userId(100L)
                .firstName("Test")
                .lastName("Admin")
                .email("old@example.com")
                .password("existing-encoded-password")
                .isActive(true)
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .build();
        organization.setStatus(Status.ACTIVE);
        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();
        request.setFirstName("Updated");
        request.setLastName("Admin");
        request.setEmail(" NEW@example.com ");

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));
        when(userRepository.findByOrganization_IdAndRole(
                1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.of(admin));
        when(userRepository.findByEmail("new@example.com"))
                .thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString()))
                .thenReturn("encoded-random-credential");
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.updateOrganizationAdmin(1L, request);

        assertEquals("new@example.com", admin.getEmail());
        assertEquals("encoded-random-credential", admin.getPassword());
        assertFalse(admin.getIsActive());
        verify(passwordEncoder).encode(argThat(value ->
                value != null && !value.toString().isBlank()
                        && value.length() == 36));
        verify(passwordResetService).createAndSendAdminEmailChangeToken(admin);
    }

    @Test
    void updateOrganizationAdmin_emailChangedWithPassword_rejectsRequest() {
        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .build();
        User admin = User.builder()
                .userId(100L)
                .email("old@example.com")
                .password("existing-encoded-password")
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .build();
        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();
        request.setFirstName("Updated");
        request.setLastName("Admin");
        request.setEmail("new@example.com");
        request.setPassword("ProvidedPassword123");

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));
        when(userRepository.findByOrganization_IdAndRole(
                1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.of(admin));
        when(userRepository.findByEmail("new@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.updateOrganizationAdmin(1L, request));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordResetService);
    }
}