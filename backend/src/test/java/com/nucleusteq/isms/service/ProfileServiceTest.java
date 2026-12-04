package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.profile.ChangePasswordRequest;
import com.nucleusteq.isms.dto.profile.ProfileResponse;
import com.nucleusteq.isms.dto.profile.UpdateProfileRequest;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    private static final Long USER_ID = 7L;

    @Mock
    private UserRepository users;

    @Mock
    private UserRoleMappingRepository roleMappings;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private ProfileService service;

    private User user;

    @BeforeEach
    void setUp() {
        Organization organization = new Organization();
        organization.setId(3L);
        organization.setName("Acme");

        user = new User();
        user.setUserId(USER_ID);
        user.setFirstName("Asha");
        user.setLastName("Rao");
        user.setEmail("asha@example.com");
        user.setPassword("encoded-old");
        user.setIsActive(true);
        user.setCreatedAt(Instant.parse("2026-01-15T10:00:00Z"));
        user.setOrganization(organization);
        user.setRole(UserRole.ORG_ADMIN);

        when(authorizationService.getCurrentUserId()).thenReturn(USER_ID);
    }

    @Test
    void getMyProfileReturnsUserOrganizationAndRoleAssignments() {
        Department department = new Department();
        department.setId(11L);
        department.setName("Engineering");

        UserRoleMapping deptHead = new UserRoleMapping();
        deptHead.setRole(Role.builder().name("DEPT_HEAD").build());
        deptHead.setDepartment(department);

        UserRoleMapping orgAdmin = new UserRoleMapping();
        orgAdmin.setRole(Role.builder().name("ORG_ADMIN").build());

        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(roleMappings.findByUser_UserId(USER_ID)).thenReturn(List.of(deptHead, orgAdmin, orgAdmin));

        ProfileResponse profile = service.getMyProfile();

        assertEquals("Asha Rao", profile.getFullName());
        assertEquals("asha@example.com", profile.getEmail());
        assertEquals(3L, profile.getOrganizationId());
        assertEquals("Acme", profile.getOrganizationName());
        assertEquals(true, profile.getActive());
        assertEquals(2, profile.getRoleAssignments().size(), "duplicate mappings are collapsed");
        assertEquals("DEPT_HEAD", profile.getRoleAssignments().get(0).getRole());
        assertEquals("Engineering", profile.getRoleAssignments().get(0).getDepartmentName());
        assertNull(profile.getRoleAssignments().get(1).getDepartmentId());
    }

    @Test
    void getMyProfileFallsBackToPrimaryRoleWhenNoMappingsExist() {
        user.setOrganization(null);
        user.setRole(UserRole.PORTAL_ADMIN);
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(roleMappings.findByUser_UserId(USER_ID)).thenReturn(List.of());

        ProfileResponse profile = service.getMyProfile();

        assertNull(profile.getOrganizationName());
        assertEquals(1, profile.getRoleAssignments().size());
        assertEquals("PORTAL_ADMIN", profile.getRoleAssignments().get(0).getRole());
    }

    @Test
    void getMyProfileThrowsWhenUserMissing() {
        when(users.findById(USER_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getMyProfile());
    }

    @Test
    void updateMyProfileTrimsNamesAndClearsBlankMiddleName() {
        user.setMiddleName("Old");
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(roleMappings.findByUser_UserId(USER_ID)).thenReturn(List.of());

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setFirstName("  Asha ");
        request.setMiddleName("   ");
        request.setLastName(" Kulkarni ");

        ProfileResponse profile = service.updateMyProfile(request);

        assertEquals("Asha", user.getFirstName());
        assertNull(user.getMiddleName());
        assertEquals("Kulkarni", user.getLastName());
        assertEquals("Asha Kulkarni", profile.getFullName());
        verify(users).save(user);
    }

    @Test
    void changePasswordEncodesAndSavesNewPassword() {
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-pass", "encoded-old")).thenReturn(true);
        when(passwordEncoder.matches("new-pass-123", "encoded-old")).thenReturn(false);
        when(passwordEncoder.encode("new-pass-123")).thenReturn("encoded-new");

        service.changePassword(passwordRequest("old-pass", "new-pass-123"));

        assertEquals("encoded-new", user.getPassword());
        verify(users).save(user);
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "encoded-old")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.changePassword(passwordRequest("wrong", "new-pass-123")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Current password is incorrect", ex.getReason());
        verify(users, never()).save(any());
    }

    @Test
    void changePasswordRejectsReusingCurrentPassword() {
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-pass", "encoded-old")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.changePassword(passwordRequest("old-pass", "old-pass")));

        assertEquals("New password must be different from the current password", ex.getReason());
        verify(users, never()).save(any());
    }

    private ChangePasswordRequest passwordRequest(String current, String next) {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword(current);
        request.setNewPassword(next);
        return request;
    }
}
