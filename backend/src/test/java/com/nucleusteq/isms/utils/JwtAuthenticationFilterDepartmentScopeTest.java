package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.model.Role;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.model.UserRoleMapping;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.security.AuthorizationContextHolder;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterDepartmentScopeTest {

    @AfterEach
    void clearAuthorizationContext() {
        AuthorizationContextHolder.clearContext();
    }

    @Test
    void acceptsDepartmentHeadTokenForGlobalDepartmentAssignedToOrganization()
            throws Exception {
        JwtTokenProvider tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(
                tokenProvider,
                "jwtSecret",
                "a-secret-key-that-is-at-least-thirty-two-bytes-long"
        );
        ReflectionTestUtils.setField(tokenProvider, "jwtExpirationMs", 3_600_000L);

        UserRepository userRepository = mock(UserRepository.class);
        UserRoleMappingRepository mappingRepository =
                mock(UserRoleMappingRepository.class);
        OrganizationDepartmentRepository organizationDepartmentRepository =
                mock(OrganizationDepartmentRepository.class);
        JwtAccessDeniedHandler accessDeniedHandler = mock(JwtAccessDeniedHandler.class);

        Organization organization = Organization.builder().id(7L).build();
        Department globalDepartment = Department.builder()
                .id(15L)
                .name("IT")
                .organization(null)
                .build();
        User user = User.builder()
                .userId(42L)
                .email("head@example.com")
                .organization(organization)
                .isActive(true)
                .build();
        UserRoleMapping mapping = UserRoleMapping.builder()
                .organization(organization)
                .department(globalDepartment)
                .role(Role.builder().name("DEPT_HEAD").build())
                .build();
        OrganizationDepartment assignment = OrganizationDepartment.builder()
                .organization(organization)
                .department(globalDepartment)
                .isActive(true)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(mappingRepository.findByUser_UserId(42L)).thenReturn(List.of(mapping));
        when(organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(15L, 7L))
                .thenReturn(Optional.of(assignment));

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                tokenProvider,
                userRepository,
                mappingRepository,
                organizationDepartmentRepository,
                accessDeniedHandler
        );
        String token = tokenProvider.generateToken(
                42L,
                "head@example.com",
                7L,
                List.of("DEPT_HEAD"),
                List.of(15L),
                "Ada",
                "Head"
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath("/api/v1/projects");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<AuthorizationContext> observedContext = new AtomicReference<>();
        FilterChain chain = (filterRequest, filterResponse) ->
                observedContext.set(AuthorizationContextHolder.getContext());

        filter.doFilterInternal(request, response, chain);

        assertNotNull(observedContext.get());
        assertEquals(Set.of(UserRoleType.DEPT_HEAD), observedContext.get().getRoles());
        assertEquals(Set.of(15L), observedContext.get().getDepartmentIds());
        verify(organizationDepartmentRepository)
                .findByDepartment_IdAndOrganization_Id(15L, 7L);
    }
}
