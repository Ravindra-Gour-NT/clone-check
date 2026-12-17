package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentRenameRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.dto.DepartmentStatusRequestDto;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.validation.DepartmentValidation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    private static final String ACTOR_EMAIL = "actor@example.com";

    @Mock
    private DepartmentRepository departmentRepository;
    @Mock
    private OrganizationDepartmentRepository organizationDepartmentRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserRoleMappingRepository userRoleMappingRepository;
    @Mock
    private DepartmentValidation departmentValidation;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private DepartmentService departmentService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ACTOR_EMAIL, "token")
        );
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void portalAdminCreatesGlobalDepartmentAndMapsItToExistingOrganizations() {
        User portalAdmin = user(UserRole.PORTAL_ADMIN, null);
        Department department = Department.builder()
                .id(20L)
                .name("IT")
                .build();
        Organization firstOrganization = organization(1L);
        Organization secondOrganization = organization(2L);

        when(userRepository.findByEmail(ACTOR_EMAIL))
                .thenReturn(Optional.of(portalAdmin));
        when(departmentRepository.save(any(Department.class))).thenReturn(department);
        when(organizationRepository.findAll())
                .thenReturn(List.of(firstOrganization, secondOrganization));
        when(organizationDepartmentRepository.saveAll(any()))
                .thenAnswer(invocation -> {
                    Iterable<?> assignments = invocation.getArgument(0);
                    assertEquals(2, ((List<?>) assignments).size());
                    return assignments;
                });

        DepartmentRequestDto request = new DepartmentRequestDto();
        request.setName(" IT ");

        DepartmentResponseDto response = departmentService.createDepartment(request);

        assertTrue(response.isGlobal());
        assertNull(response.getOrganizationId());
        verify(organizationDepartmentRepository).saveAll(any());
        verify(departmentRepository).save(argThat(saved ->
                saved.getOrganization() == null && saved.getName().equals("IT")
        ));
    }

    @Test
    void portalAdminCannotCreateGlobalNameAlreadyUsedByAnOrganization() {
        User portalAdmin = user(UserRole.PORTAL_ADMIN, null);
        when(userRepository.findByEmail(ACTOR_EMAIL))
                .thenReturn(Optional.of(portalAdmin));
        doThrow(new com.nucleusteq.isms.exceptionhandler.DuplicateResourceException(
                "A global department with this name already exists"
        )).when(departmentValidation).validateGlobalNameAvailable("IT");

        DepartmentRequestDto request = new DepartmentRequestDto();
        request.setName(" IT ");

        assertThrows(
                com.nucleusteq.isms.exceptionhandler.DuplicateResourceException.class,
                () -> departmentService.createDepartment(request)
        );
        verify(departmentRepository, never()).save(any());
        verifyNoInteractions(organizationRepository, organizationDepartmentRepository);
    }

    @Test
    void organizationAdminCreatesCustomDepartmentForTheirOwnOrganization() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        Department department = Department.builder()
                .id(25L)
                .organization(organization)
                .name("Legal")
                .build();
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(department)
                .isActive(true)
                .build();

        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(departmentRepository.save(any(Department.class))).thenReturn(department);
        when(organizationDepartmentRepository.save(any(OrganizationDepartment.class)))
                .thenReturn(assignment);

        DepartmentRequestDto request = new DepartmentRequestDto();
        request.setName("Legal");

        DepartmentResponseDto response = departmentService.createDepartment(request);

        assertFalse(response.isGlobal());
        assertEquals(8L, response.getOrganizationId());
        assertTrue(response.getActive());
        verify(organizationDepartmentRepository).save(argThat(saved ->
                saved.getOrganization().getId().equals(8L)
                        && saved.getDepartment() == department
        ));
    }

    @Test
    void organizationAdminCanChangeActivationOnlyOnTheirMapping() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        Department globalDepartment = Department.builder()
                .id(25L)
                .name("IT")
                .build();
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(globalDepartment)
                .isActive(true)
                .build();
        DepartmentStatusRequestDto request = new DepartmentStatusRequestDto();
        request.setIsActive(false);

        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(25L, 8L))
                .thenReturn(Optional.of(assignment));
        when(organizationDepartmentRepository.save(assignment)).thenReturn(assignment);

        DepartmentResponseDto response =
                departmentService.updateDepartmentStatus(25L, request);

        assertFalse(response.getActive());
        assertTrue(response.isGlobal());
        verify(organizationDepartmentRepository)
                .findByDepartment_IdAndOrganization_Id(25L, 8L);
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void departmentListUsesDepartmentHeadRoleAssignmentWhenHeadFieldIsEmpty() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        Department department = Department.builder()
                .id(25L)
                .organization(organization)
                .name("HR")
                .build();
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(department)
                .isActive(true)
                .build();
        User departmentHead = User.builder()
                .userId(34L)
                .firstName("New")
                .lastName("User")
                .build();
        UserRoleMapping headRoleAssignment = UserRoleMapping.builder()
                .user(departmentHead)
                .role(Role.builder().name("DEPARTMENT_HEAD").build())
                .organization(organization)
                .department(department)
                .build();

        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(organizationDepartmentRepository.findAllForOrganization(8L))
                .thenReturn(List.of(assignment));
        when(userRoleMappingRepository.findLatestDepartmentHeads(
                8L, List.of(25L), List.of("DEPARTMENT_HEAD", "DEPT_HEAD")))
                .thenReturn(List.of(headRoleAssignment));

        List<DepartmentResponseDto> response = departmentService.getAllDepartments();

        assertEquals(34L, response.get(0).getHeadUserId());
        assertEquals("New User", response.get(0).getHeadUserName());
        verify(userRoleMappingRepository).findLatestDepartmentHeads(
                8L, List.of(25L), List.of("DEPARTMENT_HEAD", "DEPT_HEAD"));
        verify(userRoleMappingRepository, never())
                .findFirstByOrganization_IdAndDepartment_IdAndRole_NameInOrderByCreatedAtDescIdDesc(
                        anyLong(), anyLong(), anyList());
    }

    @Test
    void portalAdminCannotChangeOrganizationDepartmentActivation() {
        User portalAdmin = user(UserRole.PORTAL_ADMIN, null);
        when(userRepository.findByEmail(ACTOR_EMAIL))
                .thenReturn(Optional.of(portalAdmin));
        DepartmentStatusRequestDto request = new DepartmentStatusRequestDto();
        request.setIsActive(false);

        assertThrows(
                AccessDeniedException.class,
                () -> departmentService.updateDepartmentStatus(25L, request)
        );
        verifyNoInteractions(organizationDepartmentRepository);
    }

    @Test
    void organizationAdminListIsScopedToTheirOrganization() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(Department.builder().id(25L).name("IT").build())
                .isActive(true)
                .build();

        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(organizationDepartmentRepository.findAllForOrganization(8L))
                .thenReturn(List.of(assignment));

        List<DepartmentResponseDto> response = departmentService.getAllDepartments();

        assertEquals(1, response.size());
        assertEquals(8L, response.get(0).getOrganizationId());
        verify(organizationDepartmentRepository).findAllForOrganization(8L);
        verify(departmentRepository, never()).findAll();
    }

    @Test
    void departmentHeadCanReadTheirOrganizationDepartments() {
        Organization organization = organization(8L);
        User deptHead = user(UserRole.DEPARTMENT_HEAD, organization);
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(Department.builder().id(25L).name("IT").build())
                .isActive(true)
                .build();

        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(deptHead));
        when(organizationDepartmentRepository.findAllForOrganization(8L))
                .thenReturn(List.of(assignment));

        List<DepartmentResponseDto> response = departmentService.getAllDepartments();

        assertEquals(1, response.size());
        assertEquals(8L, response.get(0).getOrganizationId());
    }

    @Test
    void managedDepartmentListReturnsOnlyActiveDepartmentsHeadedByCurrentUser() {
        Organization organization = organization(8L);
        User deptHead = User.builder()
                .userId(34L)
                .email(ACTOR_EMAIL)
                .role(UserRole.DEPARTMENT_HEAD)
                .organization(organization)
                .isActive(true)
                .build();
        User otherHead = User.builder()
                .userId(35L)
                .firstName("Other")
                .lastName("Head")
                .build();
        List<OrganizationDepartment> assignments = List.of(
                OrganizationDepartment.builder()
                        .organization(organization)
                        .department(Department.builder().id(25L).name("IT").build())
                        .headUser(deptHead)
                        .isActive(true)
                        .build(),
                OrganizationDepartment.builder()
                        .organization(organization)
                        .department(Department.builder().id(28L).name("Security").build())
                        .headUser(deptHead)
                        .isActive(true)
                        .build(),
                OrganizationDepartment.builder()
                        .organization(organization)
                        .department(Department.builder().id(26L).name("Finance").build())
                        .headUser(deptHead)
                        .isActive(false)
                        .build(),
                OrganizationDepartment.builder()
                        .organization(organization)
                        .department(Department.builder().id(27L).name("HR").build())
                        .headUser(otherHead)
                        .isActive(true)
                        .build());
        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(deptHead));
        when(organizationDepartmentRepository.findAllForOrganization(8L))
                .thenReturn(assignments);

        List<DepartmentResponseDto> response = departmentService.getManagedDepartments();

        assertEquals(2, response.size());
        assertEquals(25L, response.get(0).getId());
        assertEquals(34L, response.get(0).getHeadUserId());
    }

    @Test
    void departmentHeadCannotCreateDepartment() {
        User deptHead = user(UserRole.DEPARTMENT_HEAD, organization(8L));
        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(deptHead));
        DepartmentRequestDto request = new DepartmentRequestDto();
        request.setName("Legal");

        assertThrows(
                AccessDeniedException.class,
                () -> departmentService.createDepartment(request)
        );
        verifyNoInteractions(departmentRepository);
    }

    @Test
    void portalAdminListContainsOnlyGlobalDepartments() {
        User portalAdmin = user(UserRole.PORTAL_ADMIN, null);
        when(userRepository.findByEmail(ACTOR_EMAIL))
                .thenReturn(Optional.of(portalAdmin));
        when(departmentRepository.findByOrganizationIsNullOrderByNameAsc())
                .thenReturn(List.of(Department.builder().id(25L).name("IT").build()));

        List<DepartmentResponseDto> response = departmentService.getAllDepartments();

        assertEquals(1, response.size());
        assertTrue(response.get(0).isGlobal());
        assertNull(response.get(0).getActive());
        verify(organizationDepartmentRepository, never()).findAllForOrganization(any());
    }

    @Test
    void organizationAdminCannotReadDepartmentOutsideTheirOrganization() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(25L, 8L))
                .thenReturn(Optional.empty());

        assertThrows(
                com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException.class,
                () -> departmentService.getDepartmentById(25L)
        );
    }

    @Test
    void portalAdminCanRenameGlobalDepartment() {
        User portalAdmin = user(UserRole.PORTAL_ADMIN, null);
        Department globalDepartment = Department.builder()
                .id(25L)
                .name("IT")
                .build();
        when(userRepository.findByEmail(ACTOR_EMAIL))
                .thenReturn(Optional.of(portalAdmin));
        when(departmentRepository.findById(25L))
                .thenReturn(Optional.of(globalDepartment));
        when(departmentRepository.save(globalDepartment))
                .thenReturn(globalDepartment);

        DepartmentRenameRequestDto request = new DepartmentRenameRequestDto();
        request.setName(" Technology ");

        DepartmentResponseDto response =
                departmentService.renameDepartment(25L, request);

        assertEquals("Technology", globalDepartment.getName());
        assertTrue(response.isGlobal());
        assertNull(response.getOrganizationId());
        verify(departmentRepository).save(globalDepartment);
    }

    @Test
    void portalAdminCannotRenameGlobalDepartmentToDuplicateName() {
        User portalAdmin = user(UserRole.PORTAL_ADMIN, null);
        Department globalDepartment = Department.builder()
                .id(25L)
                .name("IT")
                .build();
        when(userRepository.findByEmail(ACTOR_EMAIL))
                .thenReturn(Optional.of(portalAdmin));
        when(departmentRepository.findById(25L))
                .thenReturn(Optional.of(globalDepartment));
        doThrow(new com.nucleusteq.isms.exceptionhandler.DuplicateResourceException(
                "A department with this name already exists"
        )).when(departmentValidation).validateGlobalRename(25L, "HR");

        DepartmentRenameRequestDto request = new DepartmentRenameRequestDto();
        request.setName("HR");

        assertThrows(
                com.nucleusteq.isms.exceptionhandler.DuplicateResourceException.class,
                () -> departmentService.renameDepartment(25L, request)
        );
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void organizationAdminCanRenameOwnedCustomDepartment() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        Department customDepartment = Department.builder()
                .id(25L)
                .organization(organization)
                .name("Legal")
                .build();
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(customDepartment)
                .isActive(true)
                .build();
        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(departmentRepository.findById(25L))
                .thenReturn(Optional.of(customDepartment));
        when(departmentRepository.save(customDepartment)).thenReturn(customDepartment);
        when(organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(25L, 8L))
                .thenReturn(Optional.of(assignment));

        DepartmentRenameRequestDto request = new DepartmentRenameRequestDto();
        request.setName("Compliance");

        DepartmentResponseDto response =
                departmentService.renameDepartment(25L, request);

        assertEquals("Compliance", response.getName());
        assertEquals(8L, response.getOrganizationId());
    }

    @Test
    void organizationAdminCannotRenameGlobalDepartment() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        Department globalDepartment = Department.builder()
                .id(25L)
                .name("IT")
                .build();
        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(departmentRepository.findById(25L))
                .thenReturn(Optional.of(globalDepartment));

        DepartmentRenameRequestDto request = new DepartmentRenameRequestDto();
        request.setName("Technology");

        assertThrows(
                com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException.class,
                () -> departmentService.renameDepartment(25L, request)
        );
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void organizationAdminCannotRenameDepartmentToNameUsedByAnotherMappedDepartment() {
        Organization organization = organization(8L);
        User orgAdmin = user(UserRole.ORG_ADMIN, organization);
        Department customDepartment = Department.builder()
                .id(25L)
                .organization(organization)
                .name("Legal")
                .build();
        when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(orgAdmin));
        when(departmentRepository.findById(25L))
                .thenReturn(Optional.of(customDepartment));
        doThrow(new com.nucleusteq.isms.exceptionhandler.DuplicateResourceException(
                "A department with this name already exists in your organization"
        )).when(departmentValidation)
                .validateCustomRename(8L, 25L, "it");

        DepartmentRenameRequestDto request = new DepartmentRenameRequestDto();
        request.setName(" it ");

        assertThrows(
                com.nucleusteq.isms.exceptionhandler.DuplicateResourceException.class,
                () -> departmentService.renameDepartment(25L, request)
        );
        verify(departmentRepository, never()).save(any());
    }

    private User user(UserRole role, Organization organization) {
        return User.builder()
                .email(ACTOR_EMAIL)
                .role(role)
                .organization(organization)
                .isActive(true)
                .build();
    }

    private Organization organization(Long id) {
        return Organization.builder()
                .id(id)
                .name("Organization " + id)
                .build();
    }
}
