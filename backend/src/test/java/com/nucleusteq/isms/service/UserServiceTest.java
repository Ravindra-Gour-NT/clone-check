package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private UserService userService;

    @Test
    void authenticateUser_inactiveUserIsRejected() {
        User user = User.builder()
                .email("admin@example.com")
                .password("encoded-password")
                .isActive(false)
                .role(UserRole.ORG_ADMIN)
                .build();
        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(user));

        assertThrows(IllegalArgumentException.class,
                () -> userService.authenticateUser(loginRequest()));

        verify(passwordEncoder, never()).matches(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
        verify(jwtTokenProvider, never()).generateToken(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void authenticateUser_inactiveOrganizationIsRejected() {
        Organization organization = Organization.builder()
                .status(Status.INACTIVE)
                .build();
        User user = User.builder()
                .email("admin@example.com")
                .password("encoded-password")
                .isActive(true)
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .build();
        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(user));

        assertThrows(IllegalArgumentException.class,
                () -> userService.authenticateUser(loginRequest()));

        verify(passwordEncoder, never()).matches(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void authenticateUser_activeUserAndOrganizationCanLogin() {
        Organization organization = Organization.builder()
                .status(Status.ACTIVE)
                .build();
        User user = User.builder()
                .userId(42L)
                .firstName("Org")
                .lastName("Admin")
                .email("admin@example.com")
                .password("encoded-password")
                .isActive(true)
                .role(UserRole.ORG_ADMIN)
                .organization(organization)
                .build();
        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "encoded-password"))
                .thenReturn(true);
        when(jwtTokenProvider.generateToken(
                42L, "admin@example.com", UserRole.ORG_ADMIN, "Org", "Admin"))
                .thenReturn("jwt");
        when(jwtTokenProvider.getExpirationTimeMs()).thenReturn(60000L);

        var response = userService.authenticateUser(loginRequest());

        assertEquals("jwt", response.getToken());
        verify(jwtTokenProvider).generateToken(
                42L, "admin@example.com", UserRole.ORG_ADMIN, "Org", "Admin");
    }

    private UserLoginRequest loginRequest() {
        return UserLoginRequest.builder()
                .email("admin@example.com")
                .password("password")
                .build();
    }
}
