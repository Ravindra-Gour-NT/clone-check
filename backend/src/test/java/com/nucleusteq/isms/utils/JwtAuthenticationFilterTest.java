package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private UserRepository userRepository;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void doFilterInternal_inactiveAccountDoesNotAuthenticateJwt() throws Exception {
        configureValidToken();
        when(userRepository.isActiveForAuthentication(
                "admin@example.com", Status.ACTIVE))
                .thenReturn(false);

        JwtAuthenticationFilter filter =
                new JwtAuthenticationFilter(tokenProvider, userRepository);
        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilterInternal_activeAccountAuthenticatesJwt() throws Exception {
        configureValidToken();
        when(userRepository.isActiveForAuthentication(
                "admin@example.com", Status.ACTIVE))
                .thenReturn(true);

        JwtAuthenticationFilter filter =
                new JwtAuthenticationFilter(tokenProvider, userRepository);
        filter.doFilterInternal(request, response, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    private void configureValidToken() {
        when(request.getHeader("Authorization")).thenReturn("Bearer valid-token");
        when(tokenProvider.validateToken("valid-token")).thenReturn(true);
        when(tokenProvider.getEmailFromToken("valid-token"))
                .thenReturn("admin@example.com");
        when(tokenProvider.getRoleFromToken("valid-token"))
                .thenReturn(UserRole.ORG_ADMIN);
    }
}
