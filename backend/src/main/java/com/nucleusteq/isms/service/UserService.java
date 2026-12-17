package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.AuthResponse;
import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.dto.audit.AuditEvent;
import com.nucleusteq.isms.enums.Status;
import com.nucleusteq.isms.dto.users.AssignUserRoleRequest;
import com.nucleusteq.isms.dto.users.CreateUserRequest;
import com.nucleusteq.isms.dto.users.RoleResponse;
import com.nucleusteq.isms.dto.users.UserAssignmentResponse;
import com.nucleusteq.isms.dto.users.UserResponse;
import com.nucleusteq.isms.dto.users.UpdateUserRequest;
import com.nucleusteq.isms.dto.users.UpdateUserStatusRequest;
import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.exceptionhandler.InvalidAssignmentException;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.OrganizationDepartment;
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
import com.nucleusteq.isms.utils.AuditConstants;
import com.nucleusteq.isms.validation.UserOnboardingValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private static final Set<UserRoleType> ASSIGNABLE_ROLES = Set.of(
            UserRoleType.DEPT_HEAD,
            UserRoleType.EVIDENCE_COLLECTOR,
            UserRoleType.DEPT_INTERNAL_AUDITOR,
            UserRoleType.ORG_INTERNAL_AUDITOR,
            UserRoleType.EXTERNAL_AUDITOR
    );
    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "userId", "firstName", "lastName", "email", "createdAt"
    );
    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRoleMappingRepository mappingRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserOnboardingValidator userOnboardingValidator;
    private final PasswordResetService passwordResetService;
    private final AuditService auditService;

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        return createUser(null, request);
    }

    @Transactional
    public UserResponse createUser(Long requestedOrganizationId, CreateUserRequest request) {
        userOnboardingValidator.validate(request);
        AuthorizationContext context = getUserManagementContext(requestedOrganizationId);
        Long organizationId = context.getOrganizationId();
        Organization organization = getOrganization(organizationId);
        Role role = findAssignableRole(request.getRoleId(), request.getRoleName());
        Department department = findDepartment(request.getDepartmentId(), organizationId);
        validateOnboardingScope(context, role, department);

        String email = normalizeEmail(request.getEmail());
        var existingUser = userRepository.findByEmailIgnoreCase(email);
        boolean isNewUser = existingUser.isEmpty();
        User user = existingUser
                .map(existing -> validateExistingUser(existing, organizationId))
                .orElseGet(() -> createNewUser(request, email, organization, role));

        createAssignment(user, role, department, organization);
        if (isNewUser) {
            auditService.record(
                    AuditConstants.ENTITY_USER,
                    user.getUserId(),
                    organizationId,
                    AuditConstants.ACTION_CREATE,
                    null,
                    null,
                    AuditService.values(
                            "email", user.getEmail(),
                            "role", role.getName(),
                            "departmentId", department != null ? department.getId() : null,
                            "active", user.getIsActive()
                    )
            );
        } else {
            auditService.record(
                    AuditConstants.ENTITY_USER,
                    user.getUserId(),
                    organizationId,
                    AuditConstants.ACTION_ASSIGN,
                    "Role assigned to existing user",
                    null,
                    AuditService.values(
                            "role", role.getName(),
                            "departmentId", department != null ? department.getId() : null
                    )
            );
        }
        if (isNewUser) {
            passwordResetService.createAndSendUserOnboardingToken(user);
        }
        log.info("User onboarding completed. operation=createUser userId={} organizationId={}",
                user.getUserId(), organizationId);
        return buildResponse(
                user,
                filterMappingsToActorScope(
                        context,
                        mappingRepository.findByUser_UserIdAndOrganization_Id(
                                user.getUserId(), organizationId)));
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> getRoles(Long requestedOrganizationId) {
        getUserManagementContext(requestedOrganizationId);
        return roleRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .map(role -> RoleResponse.builder()
                        .id(role.getId())
                        .name(role.getName())
                        .description(role.getDescription())
                        .build())
                .toList();
    }

    @Transactional
    public UserResponse assignRole(Long userId, AssignUserRoleRequest request) {
        return assignRole(null, userId, request);
    }

    @Transactional
    public UserResponse assignRole(
            Long requestedOrganizationId,
            Long userId,
            AssignUserRoleRequest request) {
        AuthorizationContext context = getUserManagementContext(requestedOrganizationId);
        Long organizationId = context.getOrganizationId();
        User user = userRepository.findByUserIdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found in this organization"));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InvalidAssignmentException("Cannot assign a role to an inactive user");
        }

        Role role = findAssignableRole(request.getRoleId(), request.getRoleName());
        Department department = findDepartment(request.getDepartmentId(), organizationId);
        validateRoleAssignmentScope(context, userId, role, department, organizationId);
        Organization organization = getOrganization(organizationId);
        createAssignment(user, role, department, organization);
        auditService.record(
                AuditConstants.ENTITY_USER,
                user.getUserId(),
                organizationId,
                AuditConstants.ACTION_ASSIGN,
                "Role assigned",
                null,
                AuditService.values(
                        "role", role.getName(),
                        "departmentId", department != null ? department.getId() : null
                )
        );

        log.info("Role assignment created. operation=assignRole userId={} organizationId={}",
                userId, organizationId);
        return buildResponse(
                user,
                filterMappingsToActorScope(
                        context,
                        mappingRepository.findByUser_UserIdAndOrganization_Id(
                                userId, organizationId)));
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long userId) {
        return getUserById(null, userId);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long requestedOrganizationId, Long userId) {
        AuthorizationContext context = getUserManagementContext(requestedOrganizationId);
        Long organizationId = context.getOrganizationId();
        User user = userRepository.findByUserIdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found in this organization"));
        List<UserRoleMapping> mappings =
                mappingRepository.findByUser_UserIdAndOrganization_Id(userId, organizationId);
        List<UserRoleMapping> visibleMappings = filterMappingsToActorScope(context, mappings);
        if (isDepartmentHeadOnly(context) && visibleMappings.isEmpty()) {
            throw new ResourceNotFoundException("User not found in this department");
        }
        log.info("User retrieval completed. operation=getUserById userId={} organizationId={}",
                userId, organizationId);
        return buildResponse(user, visibleMappings);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> getUsers(
            Long requestedOrganizationId,
            Long departmentId,
            Long roleId,
            Pageable pageable) {
        AuthorizationContext context = getUserManagementContext(requestedOrganizationId);
        Long organizationId = context.getOrganizationId();
        boolean departmentHead = isDepartmentHeadOnly(context);
        Set<Long> scopedDepartmentIds = departmentHead
                ? getDepartmentHeadScope(context)
                : Set.of();
        if (departmentId != null) {
            findDepartment(departmentId, organizationId);
            if (departmentHead && !scopedDepartmentIds.contains(departmentId)) {
                throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                        "You do not have access to this department");
            }
        }
        if (roleId != null && !roleRepository.existsById(roleId)) {
            throw new ResourceNotFoundException("Role not found");
        }

        Pageable safePageable = validatePageable(pageable);
        Page<User> users;
        if (departmentHead) {
            Set<Long> effectiveDepartmentIds = departmentId == null
                    ? scopedDepartmentIds
                    : Set.of(departmentId);
            if (effectiveDepartmentIds.isEmpty()) {
                return Page.empty(safePageable);
            }
            users = roleId != null
                    ? userRepository
                            .findDistinctByOrganization_IdAndRoleMappings_Role_IdAndRoleMappings_Department_IdIn(
                                    organizationId, roleId, effectiveDepartmentIds, safePageable)
                    : userRepository
                            .findDistinctByOrganization_IdAndRoleMappings_Department_IdIn(
                                    organizationId, effectiveDepartmentIds, safePageable);
        } else if (roleId != null && departmentId != null) {
            users = userRepository
                    .findDistinctByOrganization_IdAndRoleMappings_Role_IdAndRoleMappings_Department_Id(
                            organizationId, roleId, departmentId, safePageable);
        } else if (roleId != null) {
            users = userRepository.findDistinctByOrganization_IdAndRoleMappings_Role_Id(
                    organizationId, roleId, safePageable);
        } else if (departmentId != null) {
            users = userRepository.findDistinctByOrganization_IdAndRoleMappings_Department_Id(
                    organizationId, departmentId, safePageable);
        } else {
            users = userRepository.findByOrganization_Id(organizationId, safePageable);
        }
        log.info("User list retrieval completed. operation=getUsers organizationId={} "
                        + "page={} resultCount={}",
                organizationId, safePageable.getPageNumber(), users.getNumberOfElements());
        if (users.isEmpty()) {
            return users.map(user -> buildResponse(user, List.of()));
        }

        List<Long> userIds = users.getContent().stream().map(User::getUserId).toList();
        Map<Long, List<UserRoleMapping>> assignmentsByUser =
                mappingRepository.findByUser_UserIdInAndOrganization_Id(
                                userIds, organizationId)
                        .stream()
                        .collect(Collectors.groupingBy(
                                mapping -> mapping.getUser().getUserId(),
                                HashMap::new,
                                Collectors.toList()
                        ));
        return users.map(user -> {
            List<UserRoleMapping> mappings =
                    assignmentsByUser.getOrDefault(user.getUserId(), List.of());
            UserResponse response = buildResponse(
                    user, filterMappingsToActorScope(context, mappings));
            return departmentHead
                    ? response.toBuilder()
                            .statusChangeAllowed(
                                    isDepartmentHeadStatusChangeAllowed(context, mappings))
                            .roleAssignmentAllowed(
                                    isDepartmentHeadTargetAssignable(context, mappings))
                            .build()
                    : response;
        });
    }

    @Transactional
    public UserResponse updateUser(
            Long requestedOrganizationId,
            Long userId,
            UpdateUserRequest request) {
        Long organizationId = getOrganizationId(requestedOrganizationId);
        User user = userRepository.findByUserIdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found in this organization"));
        String oldFirstName = user.getFirstName();
        String oldMiddleName = user.getMiddleName();
        String oldLastName = user.getLastName();
        String oldEmail = user.getEmail();
        String email = normalizeEmail(request.getEmail());
        if (!email.equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailIgnoreCaseAndUserIdNot(email, userId)) {
            throw new DuplicateResourceException(
                    "Email is already registered with another user");
        }
        user.setFirstName(request.getFirstName().trim());
        user.setMiddleName(normalize(request.getMiddleName()));
        user.setLastName(request.getLastName().trim());
        user.setEmail(email);
        userRepository.save(user);
        auditService.record(
                AuditConstants.ENTITY_USER,
                userId,
                organizationId,
                AuditConstants.ACTION_UPDATE,
                null,
                AuditService.values(
                        "firstName", oldFirstName,
                        "middleName", oldMiddleName,
                        "lastName", oldLastName,
                        "email", oldEmail
                ),
                AuditService.values(
                        "firstName", user.getFirstName(),
                        "middleName", user.getMiddleName(),
                        "lastName", user.getLastName(),
                        "email", user.getEmail()
                )
        );
        log.info("User profile updated. operation=updateUser userId={} organizationId={}",
                userId, organizationId);
        return buildResponse(user, organizationId);
    }

    @Transactional
    public UserResponse updateUserStatus(
            Long requestedOrganizationId,
            Long userId,
            UpdateUserStatusRequest request) {
        AuthorizationContext context = getUserManagementContext(requestedOrganizationId);
        Long organizationId = context.getOrganizationId();
        User user = userRepository.findByUserIdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found in this organization"));
        List<UserRoleMapping> mappings =
                mappingRepository.findByUser_UserIdAndOrganization_Id(userId, organizationId);
        boolean oldActive = Boolean.TRUE.equals(user.getIsActive());
        boolean newActive = request.getStatus() == Status.ACTIVE;
        String reason = request.getReason() == null ? null : request.getReason().trim();
        if (!oldActive && newActive) {
            if (!context.hasRole(UserRoleType.ORG_ADMIN)) {
                throw new AccessDeniedException(
                        "Only organization administrators can reactivate accounts");
            }
            if (reason == null || reason.length() < 5) {
                throw new IllegalArgumentException(
                        "A reason of at least 5 characters is required to reactivate an account");
            }
        }
        if (isDepartmentHeadOnly(context)) {
            validateDepartmentHeadStatusChange(context, mappings);
        }
        if (oldActive && !newActive) {
            passwordResetService.invalidateOutstandingTokensForUser(userId);
        }
        user.setIsActive(newActive);
        userRepository.save(user);
        auditService.record(
                AuditConstants.ENTITY_USER,
                userId,
                organizationId,
                !oldActive && newActive
                        ? AuditConstants.ACTION_REACTIVATION
                        : AuditConstants.ACTION_STATUS_CHANGE,
                reason,
                AuditService.values("active", oldActive),
                AuditService.values("active", user.getIsActive())
        );
        log.info("User status updated. operation=updateUserStatus userId={} "
                        + "organizationId={} active={}",
                userId, organizationId, user.getIsActive());
        return buildResponse(user, filterMappingsToActorScope(context, mappings));
    }

    @Transactional
    public AuthResponse authenticateUser(UserLoginRequest request) {
        String email = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        if (!Boolean.TRUE.equals(user.getIsActive())
                || (user.getOrganization() != null
                && user.getOrganization().getStatus() != Status.ACTIVE)) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        List<UserRoleMapping> mappings =
                mappingRepository.findByUser_UserId(user.getUserId());
        Set<UserRoleType> roles = EnumSet.noneOf(UserRoleType.class);
        Set<Long> departmentIds = new java.util.HashSet<>();
        Long organizationId = user.getOrganization() == null
                ? null
                : user.getOrganization().getId();

        try {
            for (UserRoleMapping mapping : mappings) {
                if (organizationId == null) {
                    if (!"PORTAL_ADMIN".equals(mapping.getRole().getName())) {
                        throw new IllegalArgumentException("Invalid account assignments");
                    }
                } else if (mapping.getOrganization() == null
                        || !organizationId.equals(mapping.getOrganization().getId())) {
                    throw new IllegalArgumentException("Invalid account assignments");
                }
                if (mapping.getDepartment() != null) {
                    if (organizationId == null
                            || organizationDepartmentRepository
                                    .findByDepartment_IdAndOrganization_Id(
                                            mapping.getDepartment().getId(), organizationId)
                                    .filter(assignment ->
                                            Boolean.TRUE.equals(assignment.getIsActive()))
                                    .isEmpty()) {
                        throw new IllegalArgumentException("Invalid account assignments");
                    }
                }

                UserRoleType role = toRoleType(mapping.getRole().getName());
                roles.add(role);
                if (mapping.getDepartment() != null) {
                    departmentIds.add(mapping.getDepartment().getId());
                }
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        if (roles.isEmpty() || (organizationId == null
                && !roles.equals(EnumSet.of(UserRoleType.PORTAL_ADMIN)))) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        List<String> roleNames = roles.stream().map(Enum::name).toList();
        String token = jwtTokenProvider.generateToken(
                user.getUserId(),
                user.getEmail(),
                organizationId,
                roleNames,
                departmentIds.stream().sorted().toList(),
                user.getFirstName(),
                user.getLastName()
        );

        log.info("User authenticated. operation=login userId={} organizationId={}",
                user.getUserId(), organizationId);
        auditService.record(new AuditEvent(
                AuditConstants.ENTITY_USER,
                user.getUserId(),
                organizationId,
                "LOGIN_SUCCESS",
                null,
                user.getUserId(),
                null,
                AuditService.values("email", user.getEmail())
        ));
        return AuthResponse.builder()
                .token(token)
                .expiresIn(jwtTokenProvider.getExpirationTimeMs())
                .userId(user.getUserId())
                .organizationId(organizationId)
                .organizationName(
                        organizationId == null ? null : user.getOrganization().getName()
                )
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .build();
    }

    private User createNewUser(
            CreateUserRequest request,
            String email,
            Organization organization,
            Role role) {
        UserRoleType roleType = toRoleType(role.getName());
        User user = User.builder()
                .firstName(request.getFirstName().trim())
                .middleName(normalize(request.getMiddleName()))
                .lastName(request.getLastName().trim())
                .email(email)
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .role(toLegacyRole(roleType))
                .organization(organization)
                .isActive(false)
                .build();
        User savedUser = userRepository.saveAndFlush(user);
        passwordResetService.createAndSendResetToken(savedUser, true);
        return savedUser;
    }

    private User validateExistingUser(User user, Long organizationId) {
        if (user.getOrganization() == null
                || !organizationId.equals(user.getOrganization().getId())) {
            throw new DuplicateResourceException(
                    "Email is already registered with another organization");
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InvalidAssignmentException("User is inactive");
        }
        return user;
    }

    private void createAssignment(
            User user,
            Role role,
            Department department,
            Organization organization) {
        UserRoleType roleType = toRoleType(role.getName());
        if (roleType == UserRoleType.DEPT_HEAD && department == null) {
            throw new InvalidAssignmentException(
                    "Department Head role requires a department");
        }

        Long departmentId = department == null ? null : department.getId();
        boolean exists = departmentId == null
                ? mappingRepository
                        .existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartmentIsNull(
                                user.getUserId(), role.getId(), organization.getId())
                : mappingRepository
                        .existsByUser_UserIdAndRole_IdAndOrganization_IdAndDepartment_Id(
                                user.getUserId(), role.getId(), organization.getId(), departmentId);
        if (exists) {
            log.warn("Duplicate role assignment rejected. operation=createAssignment "
                    + "userId={} organizationId={} roleId={} departmentId={}",
                    user.getUserId(), organization.getId(), role.getId(), departmentId);
            throw new DuplicateResourceException(
                    "User already has this role assigned to this department");
        }

        UserRoleMapping mapping = UserRoleMapping.builder()
                .user(user)
                .role(role)
                .organization(organization)
                .department(department)
                .build();
        mappingRepository.saveAndFlush(mapping);
        if (roleType == UserRoleType.DEPT_HEAD) {
            OrganizationDepartment departmentAssignment =
                    organizationDepartmentRepository
                            .findByDepartment_IdAndOrganization_Id(
                                    departmentId,
                                    organization.getId())
                            .orElseThrow(() -> new InvalidAssignmentException(
                                    "Department is not assigned to this organization"));
            departmentAssignment.setHeadUser(user);
            organizationDepartmentRepository.save(departmentAssignment);
        }
        log.info("Role assignment persisted. operation=createAssignment userId={} "
                        + "organizationId={} roleId={} departmentId={} assignmentId={}",
                user.getUserId(), organization.getId(), role.getId(), departmentId,
                mapping.getId());
    }

    private Role findAssignableRole(Long roleId, String roleName) {
        Role role;
        if (roleId != null) {
            role = roleRepository.findById(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
            if (roleName != null && !roleName.isBlank()
                    && !normalizeRoleName(roleName).equals(normalizeRoleName(role.getName()))) {
                throw new InvalidAssignmentException(
                        "roleId and roleName identify different roles");
            }
        } else {
            role = roleRepository.findByNameIgnoreCase(normalizeRoleName(roleName))
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
        }
        UserRoleType roleType;
        try {
            roleType = toRoleType(role.getName());
        } catch (IllegalArgumentException exception) {
            throw new InvalidAssignmentException("Selected role cannot be assigned");
        }
        if (!ASSIGNABLE_ROLES.contains(roleType)) {
            log.warn("Unauthorized role assignment rejected. operation=findAssignableRole roleId={}",
                    role.getId());
            throw new InvalidAssignmentException(
                    "Selected role cannot be assigned through this API");
        }
        return role;
    }

    private Department findDepartment(Long departmentId, Long organizationId) {
        if (departmentId == null) {
            return null;
        }
        return organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(departmentId, organizationId)
                .filter(assignment -> Boolean.TRUE.equals(assignment.getIsActive()))
                .map(OrganizationDepartment::getDepartment)
                .orElseThrow(() -> {
                    log.warn("Invalid department assignment. organizationId={} departmentId={}",
                            organizationId, departmentId);
                    return new ResourceNotFoundException(
                            "Department not found or inactive in this organization");
                });
    }

    private Organization getOrganization(Long organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }

    private Long getOrganizationId(Long requestedOrganizationId) {
        AuthorizationContext context = AuthorizationContextHolder.getContextOrNull();
        if (context == null || !context.isAuthorized()
                || !context.hasRole(UserRoleType.ORG_ADMIN)
                || context.getOrganizationId() == null) {
            log.warn("Unauthorized user-management operation. operation=getOrganizationId");
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Only organization administrators can manage users");
        }
        return validateRequestedOrganization(context, requestedOrganizationId);
    }

    private AuthorizationContext getUserManagementContext(Long requestedOrganizationId) {
        AuthorizationContext context = AuthorizationContextHolder.getContextOrNull();
        if (context == null || !context.isAuthorized()
                || !context.hasAnyRole(UserRoleType.ORG_ADMIN, UserRoleType.DEPT_HEAD)
                || context.getOrganizationId() == null) {
            log.warn("Unauthorized user-management operation. operation=getUserManagementContext");
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Only organization administrators and department heads can access users");
        }
        validateRequestedOrganization(context, requestedOrganizationId);
        return context;
    }

    private Long validateRequestedOrganization(
            AuthorizationContext context,
            Long requestedOrganizationId) {
        Long authenticatedOrganizationId = context.getOrganizationId();
        if (requestedOrganizationId != null
                && !authenticatedOrganizationId.equals(requestedOrganizationId)) {
            log.warn("Cross-tenant user-management request rejected. userId={} "
                            + "authenticatedOrganizationId={} requestedOrganizationId={}",
                    context.getUserId(), authenticatedOrganizationId, requestedOrganizationId);
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You do not have access to this organization");
        }
        return authenticatedOrganizationId;
    }

    private void validateOnboardingScope(
            AuthorizationContext context,
            Role role,
            Department department) {
        if (!isDepartmentHeadOnly(context)) {
            return;
        }
        if (toRoleType(role.getName()) != UserRoleType.EVIDENCE_COLLECTOR) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Department Heads can onboard Evidence Collectors only");
        }
        if (department == null || !getDepartmentHeadScope(context).contains(department.getId())) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You can onboard users only into your assigned department");
        }
    }

    private void validateRoleAssignmentScope(
            AuthorizationContext context,
            Long targetUserId,
            Role role,
            Department department,
            Long organizationId) {
        if (!isDepartmentHeadOnly(context)) {
            return;
        }
        if (toRoleType(role.getName()) != UserRoleType.EVIDENCE_COLLECTOR) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Department Heads can assign the Evidence Collector role only");
        }
        if (department == null || !getDepartmentHeadScope(context).contains(department.getId())) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You can assign Evidence Collectors only to departments you manage");
        }

        List<UserRoleMapping> targetMappings =
                mappingRepository.findByUser_UserIdAndOrganization_Id(
                        targetUserId, organizationId);
        if (!isDepartmentHeadTargetAssignable(context, targetMappings)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You can assign roles only to users who belong exclusively to departments you manage");
        }
    }

    private void validateDepartmentHeadStatusChange(
            AuthorizationContext context,
            List<UserRoleMapping> mappings) {
        if (!isDepartmentHeadStatusChangeAllowed(context, mappings)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Department Heads can change status only for Evidence Collectors assigned exclusively to their departments");
        }
    }

    private boolean isDepartmentHeadStatusChangeAllowed(
            AuthorizationContext context,
            List<UserRoleMapping> mappings) {
        Set<Long> departmentIds = getDepartmentHeadScope(context);
        return !mappings.isEmpty()
                && mappings.stream().allMatch(mapping ->
                        mapping.getDepartment() != null
                                && departmentIds.contains(mapping.getDepartment().getId())
                                && toRoleType(mapping.getRole().getName())
                                        == UserRoleType.EVIDENCE_COLLECTOR);
    }

    private boolean isDepartmentHeadTargetAssignable(
            AuthorizationContext context,
            List<UserRoleMapping> mappings) {
        Set<Long> managedDepartmentIds = getDepartmentHeadScope(context);
        boolean belongsToManagedDepartment = mappings.stream()
                .anyMatch(mapping -> mapping.getDepartment() != null
                        && managedDepartmentIds.contains(mapping.getDepartment().getId()));
        boolean hasOutOfScopeDepartment = mappings.stream()
                .anyMatch(mapping -> mapping.getDepartment() != null
                        && !managedDepartmentIds.contains(mapping.getDepartment().getId()));
        return belongsToManagedDepartment && !hasOutOfScopeDepartment;
    }

    private List<UserRoleMapping> filterMappingsToActorScope(
            AuthorizationContext context,
            List<UserRoleMapping> mappings) {
        if (!isDepartmentHeadOnly(context)) {
            return mappings;
        }
        Set<Long> departmentIds = getDepartmentHeadScope(context);
        return mappings.stream()
                .filter(mapping -> mapping.getDepartment() != null
                        && departmentIds.contains(mapping.getDepartment().getId()))
                .toList();
    }

    private Set<Long> getDepartmentHeadScope(AuthorizationContext context) {
        if (context.getUserId() == null || context.getOrganizationId() == null) {
            return Set.of();
        }
        return mappingRepository.findByUser_UserIdAndOrganization_Id(
                        context.getUserId(), context.getOrganizationId())
                .stream()
                .filter(mapping -> {
                    try {
                        return toRoleType(mapping.getRole().getName()) == UserRoleType.DEPT_HEAD
                                && mapping.getDepartment() != null
                                && findDepartment(
                                        mapping.getDepartment().getId(),
                                        context.getOrganizationId()) != null;
                    } catch (ResourceNotFoundException exception) {
                        return false;
                    }
                })
                .map(mapping -> mapping.getDepartment().getId())
                .collect(Collectors.toSet());
    }

    private boolean isDepartmentHeadOnly(AuthorizationContext context) {
        return context.hasRole(UserRoleType.DEPT_HEAD)
                && !context.hasRole(UserRoleType.ORG_ADMIN);
    }

    private Pageable validatePageable(Pageable pageable) {
        if (pageable == null) {
            return PageRequest.of(0, 20, Sort.by("userId").ascending());
        }
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1) {
            throw new IllegalArgumentException("Invalid pagination values");
        }
        boolean validSort = pageable.getSort().stream()
                .allMatch(order -> ALLOWED_SORT_PROPERTIES.contains(order.getProperty()));
        if (!validSort) {
            throw new IllegalArgumentException("Unsupported user sort property");
        }
        return PageRequest.of(
                pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), MAX_PAGE_SIZE),
                pageable.getSort().isSorted()
                        ? pageable.getSort()
                        : Sort.by("userId").ascending()
        );
    }

    private UserResponse buildResponse(User user, Long organizationId) {
        return buildResponse(
                user,
                mappingRepository.findByUser_UserIdAndOrganization_Id(
                        user.getUserId(), organizationId)
        );
    }

    private UserResponse buildResponse(
            User user,
            Collection<UserRoleMapping> mappings) {
        List<UserAssignmentResponse> assignments = mappings.stream()
                .map(mapping -> UserAssignmentResponse.builder()
                        .mappingId(mapping.getId())
                        .roleId(mapping.getRole().getId())
                        .roleName(mapping.getRole().getName())
                        .departmentId(mapping.getDepartment() == null
                                ? null
                                : mapping.getDepartment().getId())
                        .departmentName(mapping.getDepartment() == null
                                ? null
                                : mapping.getDepartment().getName())
                        .build())
                .toList();
        Map<Long, String> roleNames = new LinkedHashMap<>();
        Map<Long, List<UserResponse.DepartmentAssignmentResponse>> departmentsByRole =
                new LinkedHashMap<>();
        for (UserRoleMapping mapping : mappings) {
            Long roleId = mapping.getRole().getId();
            roleNames.putIfAbsent(roleId, mapping.getRole().getName());
            List<UserResponse.DepartmentAssignmentResponse> departments =
                    departmentsByRole.computeIfAbsent(roleId, ignored -> new ArrayList<>());
            if (mapping.getDepartment() != null) {
                departments.add(
                        UserResponse.DepartmentAssignmentResponse.builder()
                                .id(mapping.getDepartment().getId())
                                .name(mapping.getDepartment().getName())
                                .build());
            }
        }
        List<UserResponse.RoleAssignmentResponse> roleAssignments = roleNames.entrySet().stream()
                .map(entry -> UserResponse.RoleAssignmentResponse.builder()
                        .roleId(entry.getKey())
                        .roleName(entry.getValue())
                        .departments(departmentsByRole.get(entry.getKey()))
                        .build())
                .toList();
        List<String> roles = roleAssignments.stream()
                .map(UserResponse.RoleAssignmentResponse::getRoleName)
                .toList();
        Boolean isActive = user.getIsActive();
        return UserResponse.builder()
                .userId(user.getUserId())
                .firstName(user.getFirstName())
                .middleName(user.getMiddleName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .organizationId(user.getOrganization() == null
                        ? null
                        : user.getOrganization().getId())
                .isActive(isActive)
                .status(isActive == null ? null : isActive ? "ACTIVE" : "INACTIVE")
                .roles(roles)
                .assignments(assignments)
                .roleAssignments(roleAssignments)
                .build();
    }

    private UserRoleType toRoleType(String roleName) {
        String normalizedRole = normalizeRoleName(roleName);
        return switch (normalizedRole) {
            case "DEPARTMENT_HEAD" -> UserRoleType.DEPT_HEAD;
            case "INTERNAL_AUDITOR" -> UserRoleType.ORG_INTERNAL_AUDITOR;
            default -> UserRoleType.valueOf(normalizedRole);
        };
    }

    private UserRole toLegacyRole(UserRoleType roleType) {
        return switch (roleType) {
            case DEPT_HEAD -> UserRole.DEPARTMENT_HEAD;
            case PORTAL_ADMIN -> UserRole.PORTAL_ADMIN;
            case ORG_ADMIN -> UserRole.ORG_ADMIN;
            case DEPT_INTERNAL_AUDITOR -> UserRole.DEPT_INTERNAL_AUDITOR;
            case ORG_INTERNAL_AUDITOR -> UserRole.ORG_INTERNAL_AUDITOR;
            case EVIDENCE_COLLECTOR -> UserRole.EVIDENCE_COLLECTOR;
            case EXTERNAL_AUDITOR -> UserRole.EXTERNAL_AUDITOR;
        };
    }

    private String normalizeRoleName(String roleName) {
        return roleName == null ? "" : roleName.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
