package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.PermissionType;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.repository.RolePermissionRepository;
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
    private final RolePermissionRepository rolePermissionRepository;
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

        Set<UserRoleType> roles;
        try {
            roles = roleClaims.stream()
                    .map(UserRoleType::valueOf)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(UserRoleType.class)));
        } catch (IllegalArgumentException exception) {
            log.warn("JWT contains an unrecognized role claim");
            return null;
        }

        if (organizationId == null && !roles.contains(UserRoleType.PORTAL_ADMIN)) {
            log.warn("JWT without an organization claim is only valid for PORTAL_ADMIN");
            return null;
        }

        Set<PermissionType> permissions = roles.stream()
                .flatMap(role -> rolePermissionRepository.findByRoleType(role).stream())
                .map(rolePermission -> rolePermission.getPermission())
                .collect(Collectors.toSet());

        return AuthorizationContext.builder()
                .userId(userId)
                .email(email)
                .roles(roles)
                .organizationId(organizationId)
                .departmentIds(Set.copyOf(jwtTokenProvider.getDepartmentIdsFromToken(token)))
                .firstName(jwtTokenProvider.getFirstNameFromToken(token))
                .lastName(jwtTokenProvider.getLastNameFromToken(token))
                .permissions(permissions)
                .active(true)
                .build();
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
