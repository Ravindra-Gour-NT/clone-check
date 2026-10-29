package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtTokenProvider jwtTokenProvider;
    private UserRoleMappingRepository userRoleMappingRepository;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtTokenProvider = mock(JwtTokenProvider.class);
        userRoleMappingRepository = mock(UserRoleMappingRepository.class);
        userService = new UserService(
                userRepository,
                passwordEncoder,
                jwtTokenProvider,
                userRoleMappingRepository
        );
    }

    @Test
    void portalAdminCanLoginWithNullOrganizationMapping() {
        User user = User.builder()
                .userId(42L)
                .email("admin@example.com")
                .password("encoded")
                .firstName("Portal")
                .lastName("Admin")
                .role(UserRole.ADMIN)
                .isActive(true)
                .build();
        UserRoleMapping mapping = UserRoleMapping.builder()
                .user(user)
                .role(Role.builder().name("PORTAL_ADMIN").build())
                .organization(null)
                .department(null)
                .build();

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "encoded")).thenReturn(true);
        when(userRoleMappingRepository.findByUser_UserId(user.getUserId()))
                .thenReturn(List.of(mapping));
        when(jwtTokenProvider.generateToken(
                eq(user.getUserId()),
                eq(user.getEmail()),
                isNull(),
                eq(List.of("PORTAL_ADMIN")),
                eq(List.of()),
                eq(user.getFirstName()),
                eq(user.getLastName())
        )).thenReturn("jwt");

        var response = userService.authenticateUser(
                UserLoginRequest.builder()
                        .email(user.getEmail())
                        .password("password")
                        .build()
        );

        assertEquals("jwt", response.getToken());
        verify(jwtTokenProvider).generateToken(
                user.getUserId(),
                user.getEmail(),
                null,
                List.of("PORTAL_ADMIN"),
                List.of(),
                user.getFirstName(),
                user.getLastName()
        );
    }

    @Test
    void nonPortalUserCannotLoginWithNullOrganizationMapping() {
        User user = User.builder()
                .userId(7L)
                .email("org-admin@example.com")
                .password("encoded")
                .isActive(true)
                .build();
        UserRoleMapping mapping = UserRoleMapping.builder()
                .user(user)
                .role(Role.builder().name("ORG_ADMIN").build())
                .organization(null)
                .build();

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "encoded")).thenReturn(true);
        when(userRoleMappingRepository.findByUser_UserId(user.getUserId()))
                .thenReturn(List.of(mapping));

        assertThrows(AccessDeniedException.class, () -> userService.authenticateUser(
                UserLoginRequest.builder()
                        .email(user.getEmail())
                        .password("password")
                        .build()
        ));
    }
}
