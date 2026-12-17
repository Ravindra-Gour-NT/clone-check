package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.AuthResponse;
import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.UserRole;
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
import com.nucleusteq.isms.utils.JwtTokenProvider;
import com.nucleusteq.isms.validation.UserOnboardingValidator;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceAuthenticationTest {

    @Test
    void authenticateUserIncludesOrganizationNameInResponse() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        OrganizationDepartmentRepository organizationDepartmentRepository =
                mock(OrganizationDepartmentRepository.class);
        OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
        UserRoleMappingRepository mappingRepository = mock(UserRoleMappingRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);

        Organization organization = Organization.builder()
                .id(7L)
                .name("Acme Security")
                .status(Status.ACTIVE)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("admin@acme.example")
                .password("encoded-password")
                .firstName("Ada")
                .lastName("Lovelace")
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .isActive(true)
                .build();
        UserRoleMapping roleMapping = UserRoleMapping.builder()
                .organization(organization)
                .role(Role.builder().name("ORG_ADMIN").build())
                .build();

        when(userRepository.findByEmailIgnoreCase("admin@acme.example"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "encoded-password")).thenReturn(true);
        when(mappingRepository.findByUser_UserId(42L)).thenReturn(List.of(roleMapping));

        UserService userService = new UserService(
                userRepository,
                roleRepository,
                organizationDepartmentRepository,
                organizationRepository,
                mappingRepository,
                passwordEncoder,
                jwtTokenProvider,
                new UserOnboardingValidator(),
                mock(PasswordResetService.class),
                mock(AuditService.class)
        );

        AuthResponse response = userService.authenticateUser(
                new UserLoginRequest("admin@acme.example", "password")
        );

        assertEquals(7L, response.getOrganizationId());
        assertEquals("Acme Security", response.getOrganizationName());
    }

    @Test
    void authenticateDepartmentHeadWithGlobalDepartmentAssignedToOrganization() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        OrganizationDepartmentRepository organizationDepartmentRepository =
                mock(OrganizationDepartmentRepository.class);
        OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
        UserRoleMappingRepository mappingRepository = mock(UserRoleMappingRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);

        Organization organization = Organization.builder()
                .id(7L)
                .name("Acme Security")
                .status(Status.ACTIVE)
                .build();
        Department globalDepartment = Department.builder()
                .id(15L)
                .name("IT")
                .organization(null)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("head@acme.example")
                .password("encoded-password")
                .firstName("Ada")
                .lastName("Lovelace")
                .role(UserRole.DEPARTMENT_HEAD)
                .organization(organization)
                .isActive(true)
                .build();
        UserRoleMapping roleMapping = UserRoleMapping.builder()
                .organization(organization)
                .department(globalDepartment)
                .role(Role.builder().name("DEPT_HEAD").build())
                .build();
        OrganizationDepartment departmentAssignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(globalDepartment)
                .isActive(true)
                .build();

        when(userRepository.findByEmailIgnoreCase("head@acme.example"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "encoded-password")).thenReturn(true);
        when(mappingRepository.findByUser_UserId(42L)).thenReturn(List.of(roleMapping));
        when(organizationDepartmentRepository.findByDepartment_IdAndOrganization_Id(15L, 7L))
                .thenReturn(Optional.of(departmentAssignment));

        UserService userService = new UserService(
                userRepository,
                roleRepository,
                organizationDepartmentRepository,
                organizationRepository,
                mappingRepository,
                passwordEncoder,
                jwtTokenProvider,
                new UserOnboardingValidator(),
                mock(PasswordResetService.class),
                mock(AuditService.class)
        );

        AuthResponse response = userService.authenticateUser(
                new UserLoginRequest("head@acme.example", "password")
        );

        assertEquals(7L, response.getOrganizationId());
        assertEquals(UserRole.DEPARTMENT_HEAD, response.getRole());
        verify(organizationDepartmentRepository)
                .findByDepartment_IdAndOrganization_Id(15L, 7L);
    }
}
