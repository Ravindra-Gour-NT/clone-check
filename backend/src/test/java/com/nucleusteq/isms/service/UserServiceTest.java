package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.dto.users.AssignUserRoleRequest;
import com.nucleusteq.isms.dto.users.CreateUserRequest;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.exceptionhandler.InvalidAssignmentException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.RoleRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.security.AuthorizationContextHolder;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import com.nucleusteq.isms.validation.UserOnboardingValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private OrganizationDepartmentRepository organizationDepartmentRepository;
    private OrganizationRepository organizationRepository;
    private UserRoleMappingRepository mappingRepository;
    private PasswordEncoder passwordEncoder;
    private JwtTokenProvider jwtTokenProvider;
    private UserOnboardingValidator userOnboardingValidator;
    private UserService userService;
    private Organization organization;
    private List<UserRoleMapping> savedMappings;
    private AtomicLong nextMappingId;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        organizationDepartmentRepository = mock(OrganizationDepartmentRepository.class);
        organizationRepository = mock(OrganizationRepository.class);
        mappingRepository = mock(UserRoleMappingRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtTokenProvider = mock(JwtTokenProvider.class);
        userOnboardingValidator = new UserOnboardingValidator();
        userService = new UserService(
                userRepository,
                roleRepository,
                organizationDepartmentRepository,
                organizationRepository,
                mappingRepository,
                passwordEncoder,
                jwtTokenProvider,
                userOnboardingValidator
        );
        organization = Organization.builder().id(5L).name("Example").build();
        savedMappings = new ArrayList<>();
        nextMappingId = new AtomicLong(100L);
        AuthorizationContextHolder.setContext(AuthorizationContext.builder()
                .userId(1L)
                .organizationId(5L)
                .roles(Set.of(UserRoleType.ORG_ADMIN))
                .active(true)
                .build());
        when(organizationRepository.findById(5L)).thenReturn(Optional.of(organization));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setUserId(25L);
            return saved;
        });
        when(mappingRepository.saveAndFlush(any(UserRoleMapping.class)))
                .thenAnswer(invocation -> {
                    UserRoleMapping mapping = invocation.getArgument(0);
                    mapping.setId(nextMappingId.getAndIncrement());
                    savedMappings.add(mapping);
                    return mapping;
                });
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(25L, 5L))
                .thenAnswer(invocation -> List.copyOf(savedMappings));
    }

    @AfterEach
    void tearDown() {
        AuthorizationContextHolder.clearContext();
    }

    @Test
    void reusesOneUserForMultipleDepartmentAssignments() {
        User user = existingUser();
        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
                .thenReturn(Optional.of(user));
        when(userRepository.findByUserIdAndOrganization_Id(25L, 5L))
                .thenReturn(Optional.of(user));
        mockRole(3L, "DEPT_HEAD");
        mockDepartment(10L, "HR");
        mockDepartment(11L, "IT");

        var firstResponse = userService.createUser(
                createRequest("prachi@example.com", 3L, 10L));
        var secondResponse = userService.createUser(
                createRequest("prachi@example.com", 3L, 11L));

        assertEquals(25L, firstResponse.getUserId());
        assertEquals(25L, secondResponse.getUserId());
        assertEquals(2, secondResponse.getAssignments().size());
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void assignsAnotherRoleWithoutReplacingExistingAssignments() {
        User user = existingUser();
        UserRoleMapping existingMapping = mapping(user, 3L, "DEPT_HEAD", 10L, "HR");
        savedMappings.add(existingMapping);
        when(userRepository.findByUserIdAndOrganization_Id(25L, 5L))
                .thenReturn(Optional.of(user));
        mockRole(4L, "ORG_INTERNAL_AUDITOR");
        mockDepartment(15L, "Finance");

        AssignUserRoleRequest request = new AssignUserRoleRequest();
        request.setRoleId(4L);
        request.setDepartmentId(15L);
        var response = userService.assignRole(25L, request);

        assertEquals(2, response.getAssignments().size());
        assertEquals("DEPT_HEAD", response.getAssignments().get(0).getRoleName());
        assertEquals("ORG_INTERNAL_AUDITOR", response.getAssignments().get(1).getRoleName());
    }

    @Test
    void assignsDepartmentHeadRoleToExistingOrganizationAdmin() {
        User organizationAdmin = User.builder()
                .userId(25L)
                .firstName("Aman")
                .lastName("Verma")
                .email("aman@example.com")
                .password("encoded")
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .isActive(true)
                .build();
        UserRoleMapping adminAssignment = UserRoleMapping.builder()
                .id(99L)
                .user(organizationAdmin)
                .role(Role.builder().id(2L).name("ORG_ADMIN").build())
                .organization(organization)
                .build();
        savedMappings.add(adminAssignment);
        when(userRepository.findByUserIdAndOrganization_Id(25L, 5L))
                .thenReturn(Optional.of(organizationAdmin));
        mockRole(3L, "DEPT_HEAD");
        mockDepartment(10L, "HR");

        AssignUserRoleRequest request = new AssignUserRoleRequest();
        request.setRoleId(3L);
        request.setDepartmentId(10L);
        var response = userService.assignRole(25L, request);

        assertEquals(UserRole.ORG_ADMIN, organizationAdmin.getRole());
        assertEquals(2, response.getAssignments().size());
        assertEquals("ORG_ADMIN", response.getAssignments().get(0).getRoleName());
        assertEquals("DEPT_HEAD", response.getAssignments().get(1).getRoleName());
        assertEquals(25L, response.getUserId());
        assertEquals("ACTIVE", response.getStatus());
        assertEquals(List.of("ORG_ADMIN", "DEPT_HEAD"), response.getRoles());
        assertEquals(2, response.getRoleAssignments().size());
        assertEquals("HR", response.getRoleAssignments().get(1)
                .getDepartments().get(0).getName());
    }

    @Test
    void rejectsDuplicateAssignment() {
        User user = existingUser();
        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
                .thenReturn(Optional.of(user));
        mockRole(3L, "DEPT_HEAD");
        mockDepartment(10L, "HR");
        when(mappingRepository
                .existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartment_Id(
                        25L, 3L, 5L, 10L))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> userService.createUser(
                createRequest("prachi@example.com", 3L, 10L)));
        assertEquals(0, savedMappings.size());
    }

    @Test
    void rejectsAnotherOrganizationsPathId() {
        assertThrows(
                com.nucleusteq.isms.exceptionhandler.AccessDeniedException.class,
                () -> userService.getUsers(99L, null, null,
                        org.springframework.data.domain.PageRequest.of(0, 20))
        );
    }

    @Test
    void validatesOnboardingRequestBeforeAccessingRepositories() {
        CreateUserRequest request = createRequest("new@example.com", 3L, -10L);

        assertThrows(IllegalArgumentException.class,
                () -> userService.createUser(5L, request));
        verify(organizationRepository, never()).findById(any());
    }

    @Test
    void rejectsDepartmentOutsideAuthenticatedOrganization() {
        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
                .thenReturn(Optional.empty());
        mockRole(3L, "DEPT_HEAD");
        when(organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(99L, 5L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.createUser(
                createRequest("prachi@example.com", 3L, 99L)));
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void rejectsInactiveOrganizationDepartmentAssignment() {
        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
                .thenReturn(Optional.empty());
        mockRole(4L, "EVIDENCE_COLLECTOR");
        Department department = Department.builder()
                .id(20L)
                .name("NT_DEPT")
                .organization(null)
                .build();
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(department)
                .isActive(false)
                .build();
        when(organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(20L, 5L))
                .thenReturn(Optional.of(assignment));

        assertThrows(ResourceNotFoundException.class, () -> userService.createUser(
                createRequest("prachi@example.com", 4L, 20L)));
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void assignsDepartmentHeadRoleToPortalDefaultDepartment() {
        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
                .thenReturn(Optional.empty());
        mockRole(3L, "DEPT_HEAD");
        mockGlobalDepartment(20L, "NT_DEPT");

        var response = userService.createUser(
                createRequest("prachi@example.com", 3L, 20L));

        assertEquals(25L, response.getUserId());
        assertEquals("NT_DEPT", savedMappings.get(0).getDepartment().getName());
        assertNull(savedMappings.get(0).getDepartment().getOrganization());
        verify(organizationDepartmentRepository).save(argThat(assignment ->
                assignment.getHeadUser().getUserId().equals(25L)
                        && assignment.getDepartment().getId().equals(20L)
        ));
    }

    @Test
    void organizationAdminCannotAssignPortalAdminRole() {
        when(roleRepository.findById(1L))
                .thenReturn(Optional.of(Role.builder().id(1L).name("PORTAL_ADMIN").build()));
        CreateUserRequest request = createRequest("new@example.com", 1L, 10L);

        assertThrows(InvalidAssignmentException.class,
                () -> userService.createUser(request));
        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void createsNewAccountWithEncodedPasswordAndRoleMapping() {
        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
                .thenReturn(Optional.empty());
        mockRole(3L, "DEPT_HEAD");
        mockDepartment(10L, "HR");

        var response = userService.createUser(
                createRequest("prachi@example.com", 3L, 10L));

        assertEquals(25L, response.getUserId());
        assertEquals(UserRole.DEPARTMENT_HEAD, savedMappings.get(0).getUser().getRole());
        verify(passwordEncoder).encode(anyString());
        assertEquals(1, response.getAssignments().size());
        verify(organizationDepartmentRepository).save(argThat(assignment ->
                assignment.getHeadUser().getUserId().equals(25L)
                        && assignment.getDepartment().getId().equals(10L)
        ));
    }

    @Test
    void loginIssuesTokenWithEveryRoleAndAssignment() {
        User user = existingUser();
        UserRoleMapping departmentHead = mapping(user, 3L, "DEPT_HEAD", 10L, "HR");
        UserRoleMapping auditor = mapping(user, 4L, "ORG_INTERNAL_AUDITOR", 15L, "Finance");
        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "encoded")).thenReturn(true);
        when(mappingRepository.findByUser_UserId(25L))
                .thenReturn(List.of(departmentHead, auditor));
        when(jwtTokenProvider.generateToken(
                25L,
                "prachi@example.com",
                5L,
                List.of("DEPT_HEAD", "ORG_INTERNAL_AUDITOR"),
                List.of(10L, 15L),
                "Prachi",
                "Verma"
        )).thenReturn("jwt");
        when(jwtTokenProvider.getExpirationTimeMs()).thenReturn(60_000L);

        var response = userService.authenticateUser(UserLoginRequest.builder()
                .email("prachi@example.com")
                .password("secret")
                .build());

        assertEquals("jwt", response.getToken());
        assertEquals(5L, response.getOrganizationId());
        verify(jwtTokenProvider).generateToken(
                25L,
                "prachi@example.com",
                5L,
                List.of("DEPT_HEAD", "ORG_INTERNAL_AUDITOR"),
                List.of(10L, 15L),
                "Prachi",
                "Verma"
        );
    }

    private User existingUser() {
        return User.builder()
                .userId(25L)
                .firstName("Prachi")
                .lastName("Verma")
                .email("prachi@example.com")
                .password("encoded")
                .role(UserRole.DEPARTMENT_HEAD)
                .organization(organization)
                .isActive(true)
                .build();
    }

    private CreateUserRequest createRequest(String email, Long roleId, Long departmentId) {
        CreateUserRequest request = new CreateUserRequest();
        request.setFirstName("Prachi");
        request.setLastName("Verma");
        request.setEmail(email);
        request.setRoleId(roleId);
        request.setDepartmentId(departmentId);
        return request;
    }

    private void mockRole(Long id, String name) {
        when(roleRepository.findById(id))
                .thenReturn(Optional.of(Role.builder().id(id).name(name).build()));
    }

    private void mockDepartment(Long id, String name) {
        Department department = Department.builder()
                .id(id)
                .name(name)
                .organization(organization)
                .build();
        mockDepartmentAssignment(id, department);
    }

    private void mockGlobalDepartment(Long id, String name) {
        Department department = Department.builder()
                .id(id)
                .name(name)
                .organization(null)
                .build();
        mockDepartmentAssignment(id, department);
    }

    private void mockDepartmentAssignment(Long id, Department department) {
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(department)
                .isActive(true)
                .build();
        when(organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(id, 5L))
                .thenReturn(Optional.of(assignment));
        when(organizationDepartmentRepository.save(any(OrganizationDepartment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private UserRoleMapping mapping(
            User user,
            Long roleId,
            String roleName,
            Long departmentId,
            String departmentName) {
        return UserRoleMapping.builder()
                .id(nextMappingId.getAndIncrement())
                .user(user)
                .role(Role.builder().id(roleId).name(roleName).build())
                .organization(organization)
                .department(Department.builder()
                        .id(departmentId)
                        .name(departmentName)
                        .organization(organization)
                        .build())
                .build();
    }
}
