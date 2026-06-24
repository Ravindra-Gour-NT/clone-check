package com.nucleusteq.isms.utils;

import com.nucleusteq.isms.enums.UserRole;
import com.nucleusteq.isms.model.RolePermissionRepository;
import com.nucleusteq.isms.model.UserRoleType;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.security.AuthorizationContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;

import org.springframework.stereotype.Component;

import org.springframework.util.StringUtils;

import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final RolePermissionRepository rolePermissionRepository;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request)
            throws ServletException {

        String path = request.getServletPath();

        // Skip JWT filter for public endpoints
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

                // Extract user information from JWT
                Long userId = jwtTokenProvider.getUserIdFromToken(token);
                String email = jwtTokenProvider.getEmailFromToken(token);
                UserRoleType roleType = jwtTokenProvider.getRoleTypeFromToken(token);
                Long organizationId = jwtTokenProvider.getOrganizationIdFromToken(token);
                Long departmentId = jwtTokenProvider.getDepartmentIdFromToken(token);
                String firstName = jwtTokenProvider.getFirstNameFromToken(token);
                String lastName = jwtTokenProvider.getLastNameFromToken(token);

                // Get permissions for this role
                var permissions = rolePermissionRepository.findByRoleType(roleType)
                        .stream()
                        .map(rp -> rp.getPermission())
                        .collect(java.util.stream.Collectors.toSet());

                // Build AuthorizationContext
                AuthorizationContext authContext = AuthorizationContext.builder()
                        .userId(userId)
                        .email(email)
                        .roleType(roleType)
                        .organizationId(organizationId)
                        .departmentId(departmentId)
                        .firstName(firstName)
                        .lastName(lastName)
                        .permissions(permissions)
                        .active(true)
                        .build();

                // Set AuthorizationContext in ThreadLocal
                AuthorizationContextHolder.setContext(authContext);

                // Create Spring Authentication
                Authentication authentication = new UsernamePasswordAuthenticationToken(
                        email,
                        null,
                        authContext.getAuthorities()
                );

                SecurityContextHolder.getContext().setAuthentication(authentication);

                log.debug("User {} authenticated with role {}", email, roleType);
            }

            filterChain.doFilter(request, response);

        } catch (Exception exception) {
            log.error("Could not set user authentication in security context", exception);
            filterChain.doFilter(request, response);
        } finally {
            // Clean up ThreadLocal
            AuthorizationContextHolder.clearContext();
        }
    }

    private String getJwtFromRequest(HttpServletRequest request) {

        String bearerToken =
                request.getHeader("Authorization");

        if (StringUtils.hasText(bearerToken)
                && bearerToken.startsWith("Bearer ")) {

            return bearerToken.substring(7);
        }

        return null;
    }
}