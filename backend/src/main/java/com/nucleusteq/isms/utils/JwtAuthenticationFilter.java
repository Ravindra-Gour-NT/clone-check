package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.OrganizationDepartment;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.UserRoleMappingRepository;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.security.AuthorizationContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;
    private final UserRoleMappingRepository mappingRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;
    private final JwtAccessDeniedHandler accessDeniedHandler;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith("/auth/")
                || path.startsWith("/api/health");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            String token = jwtTokenProvider.getTokenFromRequest(request);
            if (token != null && jwtTokenProvider.validateToken(token)) {
                AuthorizationContext context = buildAuthorizationContext(token);
                if (context != null) {
                    AuthorizationContextHolder.setContext(context);
                    var authentication = new UsernamePasswordAuthenticationToken(
                            context.getEmail(),
                            null,
                            context.getAuthorities()
                    );
                    authentication.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);

                    List<Long> requestedOrganizationIds;
                    try {
                        requestedOrganizationIds = getRequestedOrganizationIds(request);
                    } catch (AccessDeniedException exception) {
                        accessDeniedHandler.handle(request, response, exception);
                        return;
                    }
                    for (Long requestedOrganizationId : requestedOrganizationIds) {
                        if (!context.canAccessOrganization(requestedOrganizationId)) {
                            accessDeniedHandler.handle(
                                    request,
                                    response,
                                    new AccessDeniedException("Organization access denied")
                            );
                            return;
                        }
                    }
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            AuthorizationContextHolder.clearContext();
            SecurityContextHolder.clearContext();
        }
    }

    private AuthorizationContext buildAuthorizationContext(String token) {
        Long userId = jwtTokenProvider.getUserIdFromToken(token);
        String email = jwtTokenProvider.getEmailFromToken(token);
        Long organizationId = jwtTokenProvider.getOrganizationIdFromToken(token);
        List<String> roleClaims = jwtTokenProvider.getRolesFromToken(token);

        if (userId == null || email == null || roleClaims.isEmpty()) {
            log.warn("JWT is missing required user or role claims");
            return null;
        }

        var currentUser = userRepository.findById(userId).orElse(null);
        if (currentUser == null
                || !Boolean.TRUE.equals(currentUser.getIsActive())
                || !isUserOrganizationValid(currentUser, organizationId)) {
            log.warn("JWT belongs to an inactive or missing user. userId={}", userId);
            return null;
        }

        Set<UserRoleType> roles;
        try {
            roles = roleClaims.stream()
                    .map(UserRoleType::valueOf)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(UserRoleType.class)));
        } catch (IllegalArgumentException exception) {
            log.warn("JWT contains an unrecognized role claim");
            return null;
        }

        Set<Long> departmentIds =
                Set.copyOf(jwtTokenProvider.getDepartmentIdsFromToken(token));
        if (!isCurrentAuthorization(userId, organizationId, roles, departmentIds)) {
            log.warn("JWT authorization claims are stale. userId={} organizationId={}",
                    userId, organizationId);
            return null;
        }

        if (organizationId == null && !roles.contains(UserRoleType.PORTAL_ADMIN)) {
            log.warn("JWT without an organization claim is only valid for PORTAL_ADMIN");
            return null;
        }

        return AuthorizationContext.builder()
                .userId(userId)
                .email(email)
                .roles(roles)
                .organizationId(organizationId)
                .departmentIds(departmentIds)
                .firstName(jwtTokenProvider.getFirstNameFromToken(token))
                .lastName(jwtTokenProvider.getLastNameFromToken(token))
                .active(true)
                .build();
    }

    private boolean isCurrentAuthorization(
            Long userId,
            Long organizationId,
            Set<UserRoleType> tokenRoles,
            Set<Long> tokenDepartmentIds) {
        List<com.nucleusteq.isms.model.UserRoleMapping> mappings =
                mappingRepository.findByUser_UserId(userId);
        List<com.nucleusteq.isms.model.UserRoleMapping> tenantMappings = mappings.stream()
                .filter(mapping -> organizationId == null
                        ? mapping.getOrganization() == null
                        : mapping.getOrganization() != null
                                && organizationId.equals(mapping.getOrganization().getId()))
                .filter(mapping -> isDepartmentAssignmentValid(mapping, organizationId))
                .toList();
        Set<UserRoleType> currentRoles = tenantMappings.stream()
                .map(mapping -> mapRoleName(mapping.getRole().getName()))
                .collect(Collectors.toSet());
        Set<Long> currentDepartmentIds = tenantMappings.stream()
                .map(mapping -> mapping.getDepartment() == null
                        ? null
                        : mapping.getDepartment().getId())
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        return currentRoles.equals(tokenRoles)
                && currentDepartmentIds.equals(tokenDepartmentIds);
    }

    private boolean isDepartmentAssignmentValid(
            com.nucleusteq.isms.model.UserRoleMapping mapping,
            Long organizationId) {
        if (mapping.getDepartment() == null) {
            return true;
        }
        if (organizationId == null) {
            return false;
        }
        return organizationDepartmentRepository
                .findByDepartment_IdAndOrganization_Id(
                        mapping.getDepartment().getId(), organizationId)
                .map(OrganizationDepartment::getIsActive)
                .filter(Boolean.TRUE::equals)
                .isPresent();
    }

    private boolean isUserOrganizationValid(
            com.nucleusteq.isms.model.User user,
            Long tokenOrganizationId) {
        Long userOrganizationId = user.getOrganization() == null
                ? null
                : user.getOrganization().getId();
        return java.util.Objects.equals(userOrganizationId, tokenOrganizationId);
    }

    private UserRoleType mapRoleName(String roleName) {
        return switch (roleName.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "DEPARTMENT_HEAD" -> UserRoleType.DEPT_HEAD;
            case "INTERNAL_AUDITOR" -> UserRoleType.ORG_INTERNAL_AUDITOR;
            default -> UserRoleType.valueOf(
                    roleName.trim().toUpperCase(java.util.Locale.ROOT));
        };
    }

    private List<Long> getRequestedOrganizationIds(HttpServletRequest request) {
        List<Long> organizationIds = new ArrayList<>();
        String path = request.getServletPath();
        String[] segments = path.split("/");
        for (int i = 0; i < segments.length - 1; i++) {
            if ("organizations".equals(segments[i])) {
                Long pathOrganizationId = parseOrganizationId(segments[i + 1]);
                if (pathOrganizationId != null) {
                    organizationIds.add(pathOrganizationId);
                }
            }
        }

        for (String parameterName : List.of("organization_id", "organizationId")) {
            String[] values = request.getParameterValues(parameterName);
            if (values == null) {
                continue;
            }
            for (String value : values) {
                Long queryOrganizationId = parseOrganizationId(value);
                if (queryOrganizationId == null) {
                    throw new AccessDeniedException("Invalid organization identifier");
                }
                organizationIds.add(queryOrganizationId);
            }
        }
        return organizationIds;
    }

    private Long parseOrganizationId(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
