package com.nucleusteq.isms.service;


import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.model.PermissionType;
import com.nucleusteq.isms.model.RolePermissionRepository;
import com.nucleusteq.isms.model.UserRoleType;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.security.AuthorizationContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Service for authorization checks at the business logic layer.
 * Provides centralized authorization validation for services.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthorizationService {
    
    private final RolePermissionRepository rolePermissionRepository;
    
    /**
     * Get current user's authorization context
     */
    public AuthorizationContext getCurrentContext() {
        return AuthorizationContextHolder.getContext();
    }
    
    /**
     * Get current user ID
     */
    public Long getCurrentUserId() {
        return AuthorizationContextHolder.getCurrentUserId();
    }
    
    /**
     * Validate user can access organization
     */
    public void validateOrganizationAccess(Long organizationId) {
        AuthorizationContext context = getCurrentContext();
        
        if (!context.canAccessOrganization(organizationId)) {
            log.warn("User {} attempted unauthorized access to organization {}",
                    context.getUserId(), organizationId);
            throw new AccessDeniedException(
                "You do not have access to this organization"
            );
        }
    }
    
    /**
     * Validate user can access department
     */
    public void validateDepartmentAccess(Long departmentId) {
        AuthorizationContext context = getCurrentContext();
        
        if (!context.canAccessDepartment(departmentId)) {
            log.warn("User {} attempted unauthorized access to department {}",
                    context.getUserId(), departmentId);
            throw new AccessDeniedException(
                "You do not have access to this department"
            );
        }
    }
    
    /**
     * Validate user has specific permission
     */
    public void validatePermission(PermissionType permission) {
        AuthorizationContext context = getCurrentContext();
        
        if (!context.hasPermission(permission)) {
            log.warn("User {} attempted unauthorized action: {}",
                    context.getUserId(), permission.name());
            throw new AccessDeniedException(
                "You do not have permission to perform this action: " + permission.name()
            );
        }
    }
    
    /**
     * Validate user has any of the specified permissions
     */
    public void validateAnyPermission(PermissionType... permissions) {
        AuthorizationContext context = getCurrentContext();
        
        if (!context.hasAnyPermission(permissions)) {
            log.warn("User {} does not have any required permissions",
                    context.getUserId());
            throw new AccessDeniedException(
                "You do not have sufficient permissions to perform this action"
            );
        }
    }
    
    /**
     * Validate user has all specified permissions
     */
    public void validateAllPermissions(PermissionType... permissions) {
        AuthorizationContext context = getCurrentContext();
        
        if (!context.hasAllPermissions(permissions)) {
            log.warn("User {} does not have all required permissions",
                    context.getUserId());
            throw new AccessDeniedException(
                "You do not have all required permissions to perform this action"
            );
        }
    }
    
    /**
     * Validate user has specific role
     */
    public void validateRole(UserRoleType roleType) {
        AuthorizationContext context = getCurrentContext();
        
        if (context.getRoleType() != roleType) {
            log.warn("User {} does not have required role: {}",
                    context.getUserId(), roleType.name());
            throw new AccessDeniedException(
                "You do not have the required role to access this resource"
            );
        }
    }
    
    /**
     * Validate user has any of the specified roles
     */
    public void validateAnyRole(UserRoleType... roles) {
        AuthorizationContext context = getCurrentContext();
        
        for (UserRoleType role : roles) {
            if (context.getRoleType() == role) {
                return; // User has one of the required roles
            }
        }
        
        log.warn("User {} does not have any of the required roles",
                context.getUserId());
        throw new AccessDeniedException(
            "Your role does not have access to this resource"
        );
    }
    
    /**
     * Check if user has higher authority than another role
     */
    public boolean hasHigherAuthority(UserRoleType otherRole) {
        AuthorizationContext context = getCurrentContext();
        return context.hasHigherAuthority(otherRole);
    }
    
    /**
     * Check if user can approve/reject (for auditors)
     */
    public void validateCanApproveEvidence() {
        validateAnyRole(
            UserRoleType.DEPARTMENT_INTERNAL_AUDITOR,
            UserRoleType.ORGANIZATION_INTERNAL_AUDITOR,
            UserRoleType.EXTERNAL_AUDITOR,
            UserRoleType.ORGANIZATION_ADMIN,
            UserRoleType.PORTAL_ADMIN
        );
    }
    
    /**
     * Check if user can upload evidence
     */
    public void validateCanUploadEvidence() {
        validateAnyRole(
            UserRoleType.EVIDENCE_COLLECTOR,
            UserRoleType.DEPARTMENT_HEAD,
            UserRoleType.ORGANIZATION_ADMIN,
            UserRoleType.PORTAL_ADMIN
        );
    }
    
    /**
     * Get role hierarchy level of current user
     */
    public int getCurrentRoleHierarchyLevel() {
        AuthorizationContext context = getCurrentContext();
        return context.getRoleType().getHierarchyLevel();
    }
}