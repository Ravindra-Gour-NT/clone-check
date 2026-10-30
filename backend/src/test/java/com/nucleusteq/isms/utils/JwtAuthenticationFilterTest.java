package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.security.AuthorizationContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private JwtTokenProvider jwtTokenProvider;
    private UserRepository userRepository;
    private UserRoleMappingRepository mappingRepository;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        AuthorizationContextHolder.clearContext();
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(
                jwtTokenProvider,
                "jwtSecret",
                "test-secret-key-that-is-at-least-32-bytes-long"
        );
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpirationMs", 60_000L);
        userRepository = mock(UserRepository.class);
        mappingRepository = mock(UserRoleMappingRepository.class);
        filter = new JwtAuthenticationFilter(
                jwtTokenProvider,
                userRepository,
                mappingRepository,
                mock(JwtAccessDeniedHandler.class)
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        AuthorizationContextHolder.clearContext();
    }

    @Test
    void buildsMultiRoleDepartmentContextAndClearsItAfterTheRequest()
            throws ServletException, IOException {
        User user = User.builder()
                .userId(25L)
                .isActive(true)
                .organization(com.nucleusteq.isms.model.Organization.builder()
                        .id(5L)
                        .build())
                .build();
        when(userRepository.findById(25L)).thenReturn(Optional.of(user));
        when(mappingRepository.findByUser_UserId(25L)).thenReturn(List.of(
                mapping(25L, 3L, "DEPT_HEAD", 5L, 10L),
                mapping(25L, 3L, "DEPT_HEAD", 5L, 11L),
                mapping(25L, 6L, "ORG_INTERNAL_AUDITOR", 5L, 15L)
        ));
        String token = jwtTokenProvider.generateToken(
                25L,
                "user@example.com",
                5L,
                List.of("DEPT_HEAD", "ORG_INTERNAL_AUDITOR"),
                List.of(10L, 11L, 15L),
                "Prachi",
                "Verma"
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/api/users");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<AuthorizationContext> observedContext = new AtomicReference<>();
        FilterChain chain = (filterRequest, filterResponse) ->
                observedContext.set(AuthorizationContextHolder.getContext());

        filter.doFilterInternal(request, response, chain);

        assertEquals(2, observedContext.get().getRoles().size());
        assertEquals(java.util.Set.of(10L, 11L, 15L),
                observedContext.get().getDepartmentIds());
        assertNull(AuthorizationContextHolder.getContextOrNull());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void rejectsNonPortalAdminTokenWithoutOrganizationClaim()
            throws ServletException, IOException {
        User user = User.builder()
                .userId(7L)
                .isActive(true)
                .build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        String token = jwtTokenProvider.generateToken(
                7L,
                "org-admin@example.com",
                null,
                List.of("ORG_ADMIN"),
                List.of(),
                "Org",
                "Admin"
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/api/test");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void rejectsTokenAfterAssignmentChanges()
            throws ServletException, IOException {
        User user = User.builder()
                .userId(31L)
                .isActive(true)
                .organization(com.nucleusteq.isms.model.Organization.builder()
                        .id(5L)
                        .build())
                .build();
        when(userRepository.findById(31L)).thenReturn(Optional.of(user));
        when(mappingRepository.findByUser_UserId(31L)).thenReturn(List.of(
                mapping(31L, 3L, "DEPT_HEAD", 5L, 11L)
        ));
        String token = jwtTokenProvider.generateToken(
                31L,
                "user@example.com",
                5L,
                List.of("DEPT_HEAD"),
                List.of(10L),
                "Aman",
                "Verma"
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/api/users");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private com.nucleusteq.isms.model.UserRoleMapping mapping(
            Long userId,
            Long roleId,
            String roleName,
            Long organizationId,
            Long departmentId) {
        return com.nucleusteq.isms.model.UserRoleMapping.builder()
                .user(User.builder().userId(userId).build())
                .role(com.nucleusteq.isms.model.Role.builder()
                        .id(roleId)
                        .name(roleName)
                        .build())
                .organization(com.nucleusteq.isms.model.Organization.builder()
                        .id(organizationId)
                        .build())
                .department(com.nucleusteq.isms.model.Department.builder()
                        .id(departmentId)
                        .organization(com.nucleusteq.isms.model.Organization.builder()
                                .id(organizationId)
                                .build())
                        .build())
                .build();
    }
}
