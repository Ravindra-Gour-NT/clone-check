package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.utils.JwtAccessDeniedHandler;
import com.nucleusteq.isms.utils.JwtTokenProvider;
import org.springframework.boot.test.mock.mockito.MockBean;

/**
 * Base class for {@code @WebMvcTest} controller slices.
 *
 * <p>{@code @WebMvcTest} always registers {@code JwtAuthenticationFilter} (it is a servlet
 * filter), even with {@code addFilters = false}. Its constructor dependencies are not part of
 * the web slice, so they are mocked here once instead of in every controller test.
 * Keep this list in sync with the filter's constructor.
 */
public abstract class WebMvcSecurityMocks {

    @MockBean
    protected JwtTokenProvider tokenProvider;

    @MockBean
    protected UserRepository userRepository;

    @MockBean
    protected UserRoleMappingRepository userRoleMappingRepository;

    @MockBean
    protected OrganizationDepartmentRepository organizationDepartmentRepository;

    @MockBean
    protected JwtAccessDeniedHandler jwtAccessDeniedHandler;
}
