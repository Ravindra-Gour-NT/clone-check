package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.users.CreateUserRequest;
import com.nucleusteq.isms.dto.users.AssignUserRoleRequest;
import com.nucleusteq.isms.dto.users.UpdateUserStatusRequest;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.UserRoleType;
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
import com.nucleusteq.isms.utils.AuditConstants;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import com.nucleusteq.isms.validation.UserOnboardingValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceOnboardingTest {

    private UserRepository userRepository;
    private OrganizationDepartmentRepository organizationDepartmentRepository;
    private RoleRepository roleRepository;
    private UserRoleMappingRepository mappingRepository;
    private PasswordResetService passwordResetService;
    private PasswordEncoder passwordEncoder;
    private AuditService auditService;
    private Organization organization;
    private Role role;
    private UserService userService;
    private List<UserRoleMapping> savedMappings;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        organizationDepartmentRepository = mock(OrganizationDepartmentRepository.class);
        OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
        mappingRepository = mock(UserRoleMappingRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
        passwordResetService = mock(PasswordResetService.class);
        auditService = mock(AuditService.class);
        organization = Organization.builder().id(5L).name("Example").build();
        role = Role.builder().id(8L).name("EVIDENCE_COLLECTOR").build();
        savedMappings = new ArrayList<>();

        userService = new UserService(
                userRepository,
                roleRepository,
                organizationDepartmentRepository,
                organizationRepository,
                mappingRepository,
                passwordEncoder,
                jwtTokenProvider,
                new UserOnboardingValidator(),
                passwordResetService,
                auditService
        );

        AuthorizationContextHolder.setContext(AuthorizationContext.builder()
                .userId(1L)
                .organizationId(5L)
                .roles(Set.of(UserRoleType.ORG_ADMIN))
                .active(true)
                .build());

        when(organizationRepository.findById(5L)).thenReturn(Optional.of(organization));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-temp-password");
        when(roleRepository.findByNameIgnoreCase("EVIDENCE_COLLECTOR"))
                .thenReturn(Optional.of(role));
        when(userRepository.findByEmailIgnoreCase("collector@example.com"))
                .thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setUserId(42L);
            return saved;
        });
        when(mappingRepository.existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartmentIsNull(
                42L, 8L, 5L)).thenReturn(false);
        when(mappingRepository.saveAndFlush(any(UserRoleMapping.class))).thenAnswer(invocation -> {
            UserRoleMapping mapping = invocation.getArgument(0);
            mapping.setId(99L);
            savedMappings.add(mapping);
            return mapping;
        });
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(42L, 5L))
                .thenAnswer(invocation -> List.copyOf(savedMappings));
    }

    @AfterEach
    void tearDown() {
        AuthorizationContextHolder.clearContext();
    }

    @Test
    void createUserCreatesInactiveAccountAndSendsSetupLink() {
        CreateUserRequest request = new CreateUserRequest();
        request.setFirstName("Eve");
        request.setLastName("Collector");
        request.setEmail("collector@example.com");
        request.setRoleName("EVIDENCE_COLLECTOR");

        var response = userService.createUser(5L, request);

        assertEquals(42L, response.getUserId());
        assertFalse(response.getIsActive());
        verify(passwordResetService).createAndSendUserOnboardingToken(any(User.class));
    }

    @Test
    void updateUserStatus_reactivationRequiresReason() {
        User inactiveUser = User.builder()
                .userId(42L)
                .firstName("Inactive")
                .lastName("User")
                .email("inactive@example.com")
                .organization(organization)
                .isActive(false)
                .build();
        when(userRepository.findByUserIdAndOrganization_Id(42L, 5L))
                .thenReturn(Optional.of(inactiveUser));
        UpdateUserStatusRequest request = new UpdateUserStatusRequest();
        request.setStatus(Status.ACTIVE);

        assertThrows(IllegalArgumentException.class,
                () -> userService.updateUserStatus(5L, 42L, request));
    }

    @Test
    void updateUserStatus_orgAdminReactivatesWithReasonAndAuditEntry() {
        User inactiveUser = User.builder()
                .userId(42L)
                .firstName("Inactive")
                .lastName("User")
                .email("inactive@example.com")
                .organization(organization)
                .isActive(false)
                .build();
        String reason = "Employment reverified by organization administrator.";
        when(userRepository.findByUserIdAndOrganization_Id(42L, 5L))
                .thenReturn(Optional.of(inactiveUser));
        UpdateUserStatusRequest request = new UpdateUserStatusRequest();
        request.setStatus(Status.ACTIVE);
        request.setReason(reason);

        userService.updateUserStatus(5L, 42L, request);

        assertTrue(inactiveUser.getIsActive());
        verify(auditService).record(
                eq(AuditConstants.ENTITY_USER),
                eq(42L),
                eq(5L),
                eq(AuditConstants.ACTION_REACTIVATION),
                eq(reason),
                any(),
                any());
    }

    @Test
    void updateUserStatus_departmentHeadCannotReactivateEvenWithReason() {
        User inactiveUser = User.builder()
                .userId(42L)
                .firstName("Inactive")
                .lastName("User")
                .email("inactive@example.com")
                .organization(organization)
                .isActive(false)
                .build();
        when(userRepository.findByUserIdAndOrganization_Id(42L, 5L))
                .thenReturn(Optional.of(inactiveUser));
        AuthorizationContextHolder.setContext(AuthorizationContext.builder()
                .userId(1L)
                .organizationId(5L)
                .roles(Set.of(UserRoleType.DEPT_HEAD))
                .active(true)
                .build());
        UpdateUserStatusRequest request = new UpdateUserStatusRequest();
        request.setStatus(Status.ACTIVE);
        request.setReason("Manager confirmed account holder.");

        assertThrows(AccessDeniedException.class,
                () -> userService.updateUserStatus(5L, 42L, request));
    }

    @Test
    void updateUserStatus_invalidatesOutstandingPasswordLinksWhenDeactivating() {
        User activeUser = User.builder()
                .userId(42L)
                .firstName("Active")
                .lastName("User")
                .email("active@example.com")
                .organization(organization)
                .isActive(true)
                .build();
        when(userRepository.findByUserIdAndOrganization_Id(42L, 5L))
                .thenReturn(Optional.of(activeUser));
        UpdateUserStatusRequest request = new UpdateUserStatusRequest();
        request.setStatus(Status.INACTIVE);

        userService.updateUserStatus(5L, 42L, request);

        assertFalse(activeUser.getIsActive());
        verify(passwordResetService).invalidateOutstandingTokensForUser(42L);
    }

    @Test
    void departmentHeadCanOnboardEvidenceCollectorIntoAssignedDepartment() {
        Department department = Department.builder().id(10L).name("IT").build();
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(10L, 5L))
                .thenReturn(Optional.of(OrganizationDepartment.builder()
                        .department(department)
                        .organization(organization)
                        .isActive(true)
                        .build()));
        setDepartmentHeadContext(Set.of(10L));

        CreateUserRequest request = onboardingRequest("EVIDENCE_COLLECTOR", 10L);
        var response = userService.createUser(5L, request);

        assertEquals(42L, response.getUserId());
        assertFalse(response.getIsActive());
        assertEquals(10L, savedMappings.get(0).getDepartment().getId());
        verify(passwordResetService).createAndSendUserOnboardingToken(any(User.class));
    }

    @Test
    void departmentHeadCannotOnboardInternalAuditor() {
        Department department = Department.builder().id(10L).name("IT").build();
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(10L, 5L))
                .thenReturn(Optional.of(OrganizationDepartment.builder()
                        .department(department)
                        .organization(organization)
                        .isActive(true)
                        .build()));
        when(roleRepository.findByNameIgnoreCase("DEPT_INTERNAL_AUDITOR"))
                .thenReturn(Optional.of(Role.builder()
                        .id(9L)
                        .name("DEPT_INTERNAL_AUDITOR")
                        .build()));
        setDepartmentHeadContext(Set.of(10L));

        assertThrows(AccessDeniedException.class, () ->
                userService.createUser(5L, onboardingRequest("DEPT_INTERNAL_AUDITOR", 10L)));
    }

    @Test
    void departmentHeadCannotOnboardIntoAnotherDepartment() {
        Department otherDepartment = Department.builder().id(11L).name("Finance").build();
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(11L, 5L))
                .thenReturn(Optional.of(OrganizationDepartment.builder()
                        .department(otherDepartment)
                        .organization(organization)
                        .isActive(true)
                        .build()));
        setDepartmentHeadContext(Set.of(10L));

        assertThrows(AccessDeniedException.class, () ->
                userService.createUser(5L, onboardingRequest("EVIDENCE_COLLECTOR", 11L)));
    }

    @Test
    void departmentHeadUserListUsesAllAssignedDepartments() {
        when(userRepository.findDistinctByOrganization_IdAndRoleMappings_Department_IdIn(
                eq(5L), eq(Set.of(10L, 11L)), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(
                        List.of(), invocation.getArgument(2), 0));
        setDepartmentHeadContext(Set.of(10L, 11L));

        userService.getUsers(5L, null, null, PageRequest.of(0, 10));

        verify(userRepository).findDistinctByOrganization_IdAndRoleMappings_Department_IdIn(
                eq(5L), eq(Set.of(10L, 11L)), any(Pageable.class));
    }

    @Test
    void departmentHeadCannotFilterUsersByAnotherDepartment() {
        Department otherDepartment = Department.builder().id(11L).name("Finance").build();
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(11L, 5L))
                .thenReturn(Optional.of(OrganizationDepartment.builder()
                        .department(otherDepartment)
                        .organization(organization)
                        .isActive(true)
                        .build()));
        setDepartmentHeadContext(Set.of(10L));

        assertThrows(AccessDeniedException.class, () ->
                userService.getUsers(5L, 11L, null, PageRequest.of(0, 10)));
    }

    @Test
    void departmentHeadCanAssignCollectorRoleToExistingDepartmentUser() {
        Department department = Department.builder().id(10L).name("IT").build();
        User user = User.builder()
                .userId(51L)
                .firstName("Sam")
                .lastName("User")
                .email("sam@example.com")
                .organization(organization)
                .isActive(true)
                .build();
        UserRoleMapping existingMapping = UserRoleMapping.builder()
                .user(user)
                .role(Role.builder().id(9L).name("DEPT_INTERNAL_AUDITOR").build())
                .organization(organization)
                .department(department)
                .build();
        when(userRepository.findByUserIdAndOrganization_Id(51L, 5L))
                .thenReturn(Optional.of(user));
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(51L, 5L))
                .thenReturn(List.of(existingMapping));
        setDepartmentHeadContext(Set.of(10L));

        AssignUserRoleRequest request = new AssignUserRoleRequest();
        request.setRoleName("EVIDENCE_COLLECTOR");
        request.setDepartmentId(10L);
        userService.assignRole(5L, 51L, request);

        verify(mappingRepository).saveAndFlush(any(UserRoleMapping.class));
    }

    @Test
    void departmentHeadCanAssignMultipleCollectorsToOneDepartment() {
        Department department = Department.builder().id(10L).name("IT").build();
        User firstUser = activeDepartmentUser(61L, "first@example.com");
        User secondUser = activeDepartmentUser(62L, "second@example.com");
        when(userRepository.findByUserIdAndOrganization_Id(61L, 5L))
                .thenReturn(Optional.of(firstUser));
        when(userRepository.findByUserIdAndOrganization_Id(62L, 5L))
                .thenReturn(Optional.of(secondUser));
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(61L, 5L))
                .thenReturn(List.of(departmentMembership(firstUser, department)));
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(62L, 5L))
                .thenReturn(List.of(departmentMembership(secondUser, department)));
        setDepartmentHeadContext(Set.of(10L));

        AssignUserRoleRequest request = new AssignUserRoleRequest();
        request.setRoleName("EVIDENCE_COLLECTOR");
        request.setDepartmentId(10L);
        userService.assignRole(5L, 61L, request);
        userService.assignRole(5L, 62L, request);

        verify(mappingRepository, org.mockito.Mockito.times(2))
                .saveAndFlush(any(UserRoleMapping.class));
    }

    @Test
    void departmentHeadCannotAssignCollectorToUserFromAnotherDepartment() {
        Department otherDepartment = Department.builder().id(11L).name("Finance").build();
        User user = User.builder()
                .userId(52L)
                .email("finance@example.com")
                .organization(organization)
                .isActive(true)
                .build();
        UserRoleMapping otherDepartmentMapping = UserRoleMapping.builder()
                .user(user)
                .role(Role.builder().id(9L).name("DEPT_INTERNAL_AUDITOR").build())
                .organization(organization)
                .department(otherDepartment)
                .build();
        when(userRepository.findByUserIdAndOrganization_Id(52L, 5L))
                .thenReturn(Optional.of(user));
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(11L, 5L))
                .thenReturn(Optional.of(OrganizationDepartment.builder()
                        .department(otherDepartment)
                        .organization(organization)
                        .isActive(true)
                        .build()));
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(52L, 5L))
                .thenReturn(List.of(otherDepartmentMapping));
        setDepartmentHeadContext(Set.of(10L));

        AssignUserRoleRequest request = new AssignUserRoleRequest();
        request.setRoleName("EVIDENCE_COLLECTOR");
        request.setDepartmentId(11L);

        assertThrows(AccessDeniedException.class, () ->
                userService.assignRole(5L, 52L, request));
    }

    @Test
    void departmentHeadCannotAssignManagedDepartmentRoleToUserFromOtherDepartment() {
        Department otherDepartment = Department.builder().id(11L).name("Finance").build();
        User user = activeDepartmentUser(53L, "finance@example.com");
        when(userRepository.findByUserIdAndOrganization_Id(53L, 5L))
                .thenReturn(Optional.of(user));
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(53L, 5L))
                .thenReturn(List.of(departmentMembership(user, otherDepartment)));
        setDepartmentHeadContext(Set.of(10L));

        AssignUserRoleRequest request = new AssignUserRoleRequest();
        request.setRoleName("EVIDENCE_COLLECTOR");
        request.setDepartmentId(10L);

        assertThrows(AccessDeniedException.class, () ->
                userService.assignRole(5L, 53L, request));
    }

    @Test
    void departmentHeadListHidesOtherAssignmentsAndOnlyAllowsSafeStatusChanges() {
        Department ownDepartment = Department.builder().id(10L).name("IT").build();
        Department otherDepartment = Department.builder().id(11L).name("Finance").build();
        User user = User.builder()
                .userId(43L)
                .firstName("Eve")
                .lastName("Collector")
                .email("collector@example.com")
                .organization(organization)
                .isActive(true)
                .build();
        Role internalAuditorRole = Role.builder()
                .id(10L)
                .name("DEPT_INTERNAL_AUDITOR")
                .build();
        UserRoleMapping ownAssignment = UserRoleMapping.builder()
                .user(user)
                .role(role)
                .organization(organization)
                .department(ownDepartment)
                .build();
        UserRoleMapping otherAssignment = UserRoleMapping.builder()
                .user(user)
                .role(internalAuditorRole)
                .organization(organization)
                .department(otherDepartment)
                .build();
        when(userRepository.findDistinctByOrganization_IdAndRoleMappings_Department_IdIn(
                eq(5L), eq(Set.of(10L)), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(
                        List.of(user), invocation.getArgument(2), 1));
        when(mappingRepository.findByUser_UserIdInAndOrganization_Id(List.of(43L), 5L))
                .thenReturn(List.of(ownAssignment, otherAssignment));
        setDepartmentHeadContext(Set.of(10L));

        var response = userService.getUsers(5L, null, null, PageRequest.of(0, 10))
                .getContent()
                .get(0);

        assertEquals(List.of("EVIDENCE_COLLECTOR"), response.getRoles());
        assertEquals(1, response.getAssignments().size());
        assertEquals(10L, response.getAssignments().get(0).getDepartmentId());
        assertFalse(response.getStatusChangeAllowed());
        assertFalse(response.getRoleAssignmentAllowed());
    }

    private void setDepartmentHeadContext(Set<Long> departmentIds) {
        Role departmentHeadRole = Role.builder().id(7L).name("DEPT_HEAD").build();
        List<UserRoleMapping> departmentHeadMappings = departmentIds.stream()
                .map(departmentId -> {
                    Department department = Department.builder()
                            .id(departmentId)
                            .name("Department " + departmentId)
                            .build();
                    when(organizationDepartmentRepository
                            .findByDepartment_IdAndOrganization_Id(departmentId, 5L))
                            .thenReturn(Optional.of(OrganizationDepartment.builder()
                                    .department(department)
                                    .organization(organization)
                                    .isActive(true)
                                    .build()));
                    return UserRoleMapping.builder()
                            .user(User.builder().userId(1L).build())
                            .role(departmentHeadRole)
                            .organization(organization)
                            .department(department)
                            .build();
                })
                .toList();
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(1L, 5L))
                .thenReturn(departmentHeadMappings);
        AuthorizationContextHolder.setContext(AuthorizationContext.builder()
                .userId(1L)
                .organizationId(5L)
                .departmentIds(departmentIds)
                .roles(Set.of(UserRoleType.DEPT_HEAD))
                .active(true)
                .build());
    }

    private CreateUserRequest onboardingRequest(String roleName, Long departmentId) {
        CreateUserRequest request = new CreateUserRequest();
        request.setFirstName("Eve");
        request.setLastName("Collector");
        request.setEmail("collector@example.com");
        request.setRoleName(roleName);
        request.setDepartmentId(departmentId);
        return request;
    }

    private User activeDepartmentUser(Long userId, String email) {
        return User.builder()
                .userId(userId)
                .firstName("Collector")
                .lastName(String.valueOf(userId))
                .email(email)
                .organization(organization)
                .isActive(true)
                .build();
    }

    private UserRoleMapping departmentMembership(User user, Department department) {
        return UserRoleMapping.builder()
                .user(user)
                .role(Role.builder().id(9L).name("DEPT_INTERNAL_AUDITOR").build())
                .organization(organization)
                .department(department)
                .build();
    }
}
