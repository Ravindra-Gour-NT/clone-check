package com.nucleusteq.isms.security;

import com.nucleusteq.isms.model.PermissionType;
import com.nucleusteq.isms.model.UserRoleType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Holds user's authorization context including role, organization, department,
 * and scoped permissions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizationContext {
    
    private Long userId;
    private String email;
    private UserRoleType roleType;
    private Long organizationId;
    private Long departmentId;
    private String firstName;
    private String lastName;
    private Set<PermissionType> permissions;
    private boolean active;
    
    /**
     * Check if user can access a specific organization
     */
    public boolean canAccessOrganization(Long targetOrgId) {
        // PORTAL_ADMIN can access any organization
        if (roleType == UserRoleType.PORTAL_ADMIN) {
            return true;
        }
        // Others can only access their own organization
        return organizationId != null && organizationId.equals(targetOrgId);
    }
    
    /**
     * Check if user can access a specific department
     */
    public boolean canAccessDepartment(Long targetDeptId) {
        // PORTAL_ADMIN can access any department
        if (roleType == UserRoleType.PORTAL_ADMIN) {
            return true;
        }
        // ORGANIZATION_ADMIN can access any department in their org
        if (roleType == UserRoleType.ORGANIZATION_ADMIN) {
            return true;
        }
        // DEPARTMENT_HEAD and others with department scope can only access their department
        return departmentId != null && departmentId.equals(targetDeptId);
    }
    
    /**
     * Check if user has a specific permission
     */
    public boolean hasPermission(PermissionType permission) {
        return permissions != null && permissions.contains(permission);
    }
    
    /**
     * Check if user has any of the provided permissions
     */
    public boolean hasAnyPermission(PermissionType... permissions) {
        if (this.permissions == null) {
            return false;
        }
        return Arrays.stream(permissions).anyMatch(this.permissions::contains);
    }
    
    /**
     * Check if user has all of the provided permissions
     */
    public boolean hasAllPermissions(PermissionType... permissions) {
        if (this.permissions == null) {
            return false;
        }
        return Arrays.stream(permissions).allMatch(this.permissions::contains);
    }
    
    /**
     * Check if user role has higher authority than another role
     */
    public boolean hasHigherAuthority(UserRoleType otherRole) {
        return roleType.hasHigherAuthority(otherRole);
    }
    
    /**
     * Convert to Spring Security GrantedAuthority
     */
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<GrantedAuthority> authorities = new HashSet<>();
        
        // Add role-based authority
        authorities.add(new SimpleGrantedAuthority("ROLE_" + roleType.name()));
        
        // Add permission-based authorities
        if (permissions != null) {
            authorities.addAll(
                permissions.stream()
                    .map(p -> new SimpleGrantedAuthority("PERMISSION_" + p.name()))
                    .collect(Collectors.toSet())
            );
        }
        
        return authorities;
    }
    
    /**
     * Check if user is active and authorized
     */
    public boolean isAuthorized() {
        return active && userId != null && roleType != null;
    }
    
    /**
     * Get user's scope information as a string (for logging)
     */
    public String getScopeInfo() {
        return String.format(
            "User:%d | Role:%s | Org:%d | Dept:%s",
            userId,
            roleType.name(),
            organizationId,
            departmentId != null ? departmentId : "N/A"
        );
    }
}