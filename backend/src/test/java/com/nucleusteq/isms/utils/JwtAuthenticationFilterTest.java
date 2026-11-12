//package com.nucleusteq.isms.utils;
//
//import com.nucleusteq.isms.repository.UserRepository;
//import com.nucleusteq.isms.repository.UserRoleMappingRepository;
//import com.nucleusteq.isms.security.AuthorizationContext;
//import com.nucleusteq.isms.security.AuthorizationContextHolder;
//import jakarta.servlet.FilterChain;
//import org.junit.jupiter.api.AfterEach;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.springframework.security.core.context.SecurityContextHolder;
//import org.springframework.test.util.ReflectionTestUtils;
//
//import static org.junit.jupiter.api.Assertions.assertNull;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
//class JwtAuthenticationFilterTest {
//
//    private UserRepository userRepository;
//    private UserRoleMappingRepository mappingRepository;
//    private JwtAuthenticationFilter filter;
//
//
//    @AfterEach
//        SecurityContextHolder.clearContext();
//        AuthorizationContextHolder.clearContext();
//    }
//
//    @Test
//    void buildsMultiRoleDepartmentContextAndClearsItAfterTheRequest()
//            throws ServletException, IOException {
//        User user = User.builder()
//                .userId(25L)
//                .isActive(true)
//                .organization(com.nucleusteq.isms.model.Organization.builder()
//                        .id(5L)
//                        .build())
//                .build();
//        when(userRepository.findById(25L)).thenReturn(Optional.of(user));
//        when(mappingRepository.findByUser_UserId(25L)).thenReturn(List.of(
//                mapping(25L, 3L, "DEPT_HEAD", 5L, 10L),
//                mapping(25L, 3L, "DEPT_HEAD", 5L, 11L),
//                mapping(25L, 6L, "ORG_INTERNAL_AUDITOR", 5L, 15L)
//        ));
//        String token = jwtTokenProvider.generateToken(
//                25L,
//                "user@example.com",
//                5L,
//                List.of("DEPT_HEAD", "ORG_INTERNAL_AUDITOR"),
//                List.of(10L, 11L, 15L),
//                "Prachi",
//                "Verma"
//        );
//        MockHttpServletRequest request = new MockHttpServletRequest();
//        request.setServletPath("/api/users");
//        request.addHeader("Authorization", "Bearer " + token);
//        MockHttpServletResponse response = new MockHttpServletResponse();
//        AtomicReference<AuthorizationContext> observedContext = new AtomicReference<>();
//        FilterChain chain = (filterRequest, filterResponse) ->
//                observedContext.set(AuthorizationContextHolder.getContext());
//
//        filter.doFilterInternal(request, response, chain);
//
//        assertEquals(2, observedContext.get().getRoles().size());
//        assertEquals(java.util.Set.of(10L, 11L, 15L),
//                observedContext.get().getDepartmentIds());
//        assertNull(AuthorizationContextHolder.getContextOrNull());
//        assertNull(SecurityContextHolder.getContext().getAuthentication());
//    }
//
//    @Test
//
//
//        verify(chain).doFilter(request, response);
//        assertNull(SecurityContextHolder.getContext().getAuthentication());
//    }
//
//    @Test
//
//
//    }
//
//    }
//}
