package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.users.CreateUserRequest;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.Organization;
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

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceOnboardingTest {

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private UserRoleMappingRepository mappingRepository;
    private PasswordResetService passwordResetService;
    private PasswordEncoder passwordEncoder;
    private Organization organization;
    private Role role;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        OrganizationDepartmentRepository organizationDepartmentRepository =
                mock(OrganizationDepartmentRepository.class);
        OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
        mappingRepository = mock(UserRoleMappingRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
        passwordResetService = mock(PasswordResetService.class);
        organization = Organization.builder().id(5L).name("Example").build();
        role = Role.builder().id(8L).name("EVIDENCE_COLLECTOR").build();

        userService = new UserService(
                userRepository,
                roleRepository,
                organizationDepartmentRepository,
                organizationRepository,
                mappingRepository,
                passwordEncoder,
                jwtTokenProvider,
                new UserOnboardingValidator(),
                passwordResetService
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
            return mapping;
        });
        when(mappingRepository.findByUser_UserIdAndOrganization_Id(42L, 5L))
                .thenAnswer(invocation -> List.of(UserRoleMapping.builder()
                        .id(99L)
                        .user(User.builder().userId(42L).build())
                        .role(role)
                        .organization(organization)
                        .build()));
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
}
