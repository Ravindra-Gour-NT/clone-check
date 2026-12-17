package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.*;
import com.nucleusteq.isms.enums.*;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Address;
import com.nucleusteq.isms.model.Contact;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.AddressRepository;
import com.nucleusteq.isms.repository.ContactRepository;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.ProjectRepository;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationOnboardingServiceTest {

    @Mock
    private OrganizationOnboardingValidation validation;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private ProjectRepository projectRepository;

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
    @Mock
    private AuditService auditService;

    @Mock
    private ProjectAllocationService projectAllocationService;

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
    void onboardOrganization_withInitialProjectCreatesProjectBeforeAdminSetup() {
        OrganizationOnboardingRequest request = onboardingRequestWithInitialProject();
        Role orgAdminRole = Role.builder().name("ORG_ADMIN").build();
        when(roleRepository.findByName("ORG_ADMIN")).thenReturn(Optional.of(orgAdminRole));
        when(organizationRepository.save(any(Organization.class))).thenAnswer(invocation -> {
            Organization organization = invocation.getArgument(0);
            organization.setId(5L);
            return organization;
        });
        when(departmentRepository.findByOrganizationIsNullOrderByNameAsc())
                .thenReturn(List.of());
        when(addressRepository.save(any(Address.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(contactRepository.save(any(Contact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-initial-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User admin = invocation.getArgument(0);
            admin.setUserId(15L);
            return admin;
        });
        when(projectAllocationService.allotProject(
                eq(5L),
                any(com.nucleusteq.isms.dto.project.ProjectAllotRequest.class)
        )).thenReturn(com.nucleusteq.isms.dto.project.ProjectResponse.builder()
                .id(25L)
                .name("Test Organization SOC 2")
                .totalControls(3)
                .build());

        OrganizationOnboardingResponse response = service.onboardOrganization(request);

        assertEquals("ACTIVE", response.getOrganization().getStatus());
        assertNotNull(response.getAllottedProject());
        assertEquals(25L, response.getAllottedProject().getId());
        assertFalse(response.getAdmin().getIsActive());
        verify(projectAllocationService).allotProject(5L, request.getInitialProject());
        verify(passwordResetService).createAndSendResetToken(any(User.class), eq(true));
    }

    @Test
    void getOrganizationsPageReturnsCurrentPageAndUnfilteredStatusCounts() {
        Organization active = Organization.builder()
                .id(1L)
                .name("Acme")
                .planType(com.nucleusteq.isms.enums.PlanType.STARTER)
                .status(Status.ACTIVE)
                .build();
        User pendingAdmin = User.builder()
                .userId(10L)
                .firstName("Acme")
                .lastName("Admin")
                .email("admin@acme.example")
                .role(UserRole.ORG_ADMIN)
                .isActive(false)
                .organization(active)
                .build();
        Pageable pageable = PageRequest.of(0, 10);
        when(organizationRepository.findAll(
                org.mockito.ArgumentMatchers.<Specification<Organization>>any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(active), pageable, 1));
        when(organizationRepository.countOrganizationsByStatus())
                .thenReturn(List.<Object[]>of(
                        new Object[]{Status.ACTIVE, 3L},
                        new Object[]{Status.INACTIVE, 2L}));
        when(projectRepository.findOrganizationIdsWithProjects(List.of(1L)))
                .thenReturn(List.of(1L));
        when(userRepository.findByOrganization_IdInAndRoleOrderByUserIdAsc(
                List.of(1L),
                UserRole.ORG_ADMIN
        )).thenReturn(List.of(pendingAdmin));

        OrganizationPageResponse response =
                service.getOrganizationsPage("", "ALL", 0, 10);

        assertEquals(List.of(1L), response.getContent().stream()
                .map(OrganizationSummaryResponse::getId)
                .toList());
        assertEquals(5, response.getOrganizationCount());
        assertEquals(3, response.getActiveCount());
        assertEquals(2, response.getInactiveCount());
        assertEquals(1, response.getTotalElements());
        assertTrue(response.getContent().get(0).isHasProject());
        assertEquals("Acme Admin", response.getContent().get(0).getAdminName());
        assertEquals("admin@acme.example", response.getContent().get(0).getAdminEmail());
        assertEquals("PASSWORD_PENDING",
                response.getContent().get(0).getAdminOnboardingStatus());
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
        User admin = User.builder().userId(10L).build();

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));
        when(userRepository.findByOrganization_IdAndRole(1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.of(admin));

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
        verify(passwordResetService).invalidateOutstandingTokensForUser(10L);
    }

    private OrganizationOnboardingRequest onboardingRequestWithInitialProject() {
        OrganizationOnboardingRequest request = new OrganizationOnboardingRequest();
        OrganizationOnboardingRequest.OrganizationDetails organization =
                new OrganizationOnboardingRequest.OrganizationDetails();
        organization.setName("Test Organization");
        organization.setPlanType(PlanType.STARTER);
        request.setOrganization(organization);

        OrganizationOnboardingRequest.AddressDetails address =
                new OrganizationOnboardingRequest.AddressDetails();
        address.setAddressLine("1 Test Road");
        address.setCity("Test City");
        address.setCountry("India");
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
        request.setAdmin(admin);

        request.setInitialProject(com.nucleusteq.isms.dto.project.ProjectAllotRequest.builder()
                .templateId(3L)
                .name("Test Organization SOC 2")
                .build());
        return request;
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
        request.setPassword("Provided-Password123");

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

    @Test
    void updateOrganizationAdmin_weakPassword_rejectsRequest() {
        Organization organization = Organization.builder()
                .id(1L)
                .name("Test Organization")
                .status(Status.ACTIVE)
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
        OrganizationAdminUpdateRequest request =
                new OrganizationAdminUpdateRequest();
        request.setFirstName("Updated");
        request.setLastName("Admin");
        request.setEmail("admin@example.com");
        request.setPassword("weak");

        when(organizationRepository.findById(1L))
                .thenReturn(Optional.of(organization));
        when(userRepository.findByOrganization_IdAndRole(
                1L, UserRole.ORG_ADMIN))
                .thenReturn(Optional.of(admin));
        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateOrganizationAdmin(1L, request));

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }
}