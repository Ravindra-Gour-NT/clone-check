package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.repository.RolePermissionRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import jakarta.servlet.ServletException;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static java.util.List.of;

class JwtAuthenticationFilterTest {

    private JwtTokenProvider jwtTokenProvider;
    private RolePermissionRepository rolePermissionRepository;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(
                jwtTokenProvider,
                "jwtSecret",
                "test-secret-key-that-is-at-least-32-bytes-long"
        );
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpirationMs", 60_000L);
        rolePermissionRepository = mock(RolePermissionRepository.class);
        when(rolePermissionRepository.findByRoleType(any())).thenReturn(of());
        filter = new JwtAuthenticationFilter(
                jwtTokenProvider,
                rolePermissionRepository,
                mock(JwtAccessDeniedHandler.class)
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void acceptsPortalAdminTokenWithoutOrganizationClaim()
            throws ServletException, IOException {
        String token = jwtTokenProvider.generateToken(
                42L,
                "admin@example.com",
                null,
                of("PORTAL_ADMIN"),
                of(),
                "Portal",
                "Admin"
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/api/organizations/1");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    void rejectsNonPortalAdminTokenWithoutOrganizationClaim()
            throws ServletException, IOException {
        String token = jwtTokenProvider.generateToken(
                7L,
                "org-admin@example.com",
                null,
                of("ORG_ADMIN"),
                of(),
                "Org",
                "Admin"
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/api/test");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }
}
