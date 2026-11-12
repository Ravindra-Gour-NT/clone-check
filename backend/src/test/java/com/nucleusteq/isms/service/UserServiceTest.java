//package com.nucleusteq.isms.service;
//
//import com.nucleusteq.isms.dto.UserLoginRequest;
//import com.nucleusteq.isms.enums.UserRole;
//import com.nucleusteq.isms.enums.UserRoleType;
//import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
//import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
//import com.nucleusteq.isms.exceptionhandler.InvalidAssignmentException;
//import com.nucleusteq.isms.model.Department;
//import com.nucleusteq.isms.model.Organization;
//import com.nucleusteq.isms.model.OrganizationDepartment;
//import com.nucleusteq.isms.model.Role;
//import com.nucleusteq.isms.model.User;
//import com.nucleusteq.isms.model.UserRoleMapping;
//import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
//import com.nucleusteq.isms.repository.OrganizationRepository;
//import com.nucleusteq.isms.repository.RoleRepository;
//import com.nucleusteq.isms.repository.UserRepository;
//import com.nucleusteq.isms.repository.UserRoleMappingRepository;
//import com.nucleusteq.isms.security.AuthorizationContext;
//import com.nucleusteq.isms.security.AuthorizationContextHolder;
//import com.nucleusteq.isms.utils.JwtTokenProvider;
//import com.nucleusteq.isms.validation.UserOnboardingValidator;
//import org.junit.jupiter.api.AfterEach;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.springframework.security.crypto.password.PasswordEncoder;
//
//import java.util.ArrayList;
//import java.util.List;
//import java.util.Optional;
//import java.util.Set;
//import java.util.concurrent.atomic.AtomicLong;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertNull;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.anyString;
//import static org.mockito.ArgumentMatchers.argThat;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.never;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
//class UserServiceTest {
//
//    private UserRepository userRepository;
//    private PasswordEncoder passwordEncoder;
//    private JwtTokenProvider jwtTokenProvider;
//    private UserService userService;
//    private Organization organization;
//    private List<UserRoleMapping> savedMappings;
//    private AtomicLong nextMappingId;
//
//    @BeforeEach
//    void setUp() {
//        userRepository = mock(UserRepository.class);
//        roleRepository = mock(RoleRepository.class);
//        organizationDepartmentRepository = mock(OrganizationDepartmentRepository.class);
//        organizationRepository = mock(OrganizationRepository.class);
//        mappingRepository = mock(UserRoleMappingRepository.class);
//        passwordEncoder = mock(PasswordEncoder.class);
//        jwtTokenProvider = mock(JwtTokenProvider.class);
//        userOnboardingValidator = new UserOnboardingValidator();
//        userService = new UserService(
//                userRepository,
//                roleRepository,
//                organizationDepartmentRepository,
//                organizationRepository,
//                mappingRepository,
//                passwordEncoder,
//                jwtTokenProvider,
//                userOnboardingValidator
//        );
//        organization = Organization.builder().id(5L).name("Example").build();
//        savedMappings = new ArrayList<>();
//        nextMappingId = new AtomicLong(100L);
//        AuthorizationContextHolder.setContext(AuthorizationContext.builder()
//                .userId(1L)
//                .organizationId(5L)
//                .roles(Set.of(UserRoleType.ORG_ADMIN))
//                .active(true)
//                .build());
//        when(organizationRepository.findById(5L)).thenReturn(Optional.of(organization));
//        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
//        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
//            User saved = invocation.getArgument(0);
//            saved.setUserId(25L);
//            return saved;
//        });
//        when(mappingRepository.saveAndFlush(any(UserRoleMapping.class)))
//                .thenAnswer(invocation -> {
//                    UserRoleMapping mapping = invocation.getArgument(0);
//                    mapping.setId(nextMappingId.getAndIncrement());
//                    savedMappings.add(mapping);
//                    return mapping;
//                });
//        when(mappingRepository.findByUser_UserIdAndOrganization_Id(25L, 5L))
//                .thenAnswer(invocation -> List.copyOf(savedMappings));
//    }
//
//    @AfterEach
//    void tearDown() {
//        AuthorizationContextHolder.clearContext();
//    }
//
//    @Test
//    void reusesOneUserForMultipleDepartmentAssignments() {
//        User user = existingUser();
//        when(userRepository.findByEmailIgnoreCase("prachi@example.com"))
//                .thenReturn(Optional.of(user));
//        when(userRepository.findByUserIdAndOrganization_Id(25L, 5L))
//                .thenReturn(Optional.of(user));
//        mockRole(3L, "DEPT_HEAD");
//        mockDepartment(10L, "HR");
//        mockDepartment(11L, "IT");
//
//        var firstResponse = userService.createUser(
//                createRequest("prachi@example.com", 3L, 10L));
//        var secondResponse = userService.createUser(
//                createRequest("prachi@example.com", 3L, 11L));
//
//        assertEquals(25L, firstResponse.getUserId());
//        assertEquals(25L, secondResponse.getUserId());
//        assertEquals(2, secondResponse.getAssignments().size());
//        verify(userRepository, never()).saveAndFlush(any(User.class));
//    }
//
//    @Test
//                .thenReturn(Optional.of(user));
//        mockRole(4L, "ORG_INTERNAL_AUDITOR");
//        mockDepartment(15L, "Finance");
//
//
//    }
//
//    @Test
//                .isActive(true)
//                .organization(organization)
//                .build();
//                .thenReturn(Optional.of(user));
//        mockRole(3L, "DEPT_HEAD");
//        mockDepartment(10L, "HR");
//        when(mappingRepository
//                .existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartment_Id(
//                        25L, 3L, 5L, 10L))
//                .thenReturn(true);
//
//        assertThrows(DuplicateResourceException.class, () -> userService.createUser(
//                createRequest("prachi@example.com", 3L, 10L)));
//        assertEquals(0, savedMappings.size());
//    }
//
//    @Test
//    void rejectsAnotherOrganizationsPathId() {
//        assertThrows(
//                com.nucleusteq.isms.exceptionhandler.AccessDeniedException.class,
//                () -> userService.getUsers(99L, null, null,
//                        org.springframework.data.domain.PageRequest.of(0, 20))
//        );
//    }
//
//    @Test
//    void validatesOnboardingRequestBeforeAccessingRepositories() {
//        CreateUserRequest request = createRequest("new@example.com", 3L, -10L);
//
//        assertThrows(IllegalArgumentException.class,
//
//    }
//
//    @Test
//                .build();
//                .organization(organization)
//                .department(department)
//                .isActive(false)
//                .build();
//                .thenReturn(Optional.of(user));
//        when(jwtTokenProvider.generateToken(
//
//
//        assertEquals("jwt", response.getToken());
//        assertEquals(5L, response.getOrganizationId());
//        verify(jwtTokenProvider).generateToken(
//    }
//
//                .build();
//    }
//}
