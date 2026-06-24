package com.nucleusteq.isms.security;

import com.nucleusteq.isms.exceptionhandler.AccessDeniedException;
import com.nucleusteq.isms.model.PermissionType;
import com.nucleusteq.isms.model.UserRoleType;
import com.nucleusteq.isms.security.annotations.RequireDepartmentAccess;
import com.nucleusteq.isms.security.annotations.RequireOrganizationAccess;
import com.nucleusteq.isms.security.annotations.RequirePermission;
import com.nucleusteq.isms.security.annotations.RequireRoleType;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * AOP Aspect for authorization checks.
 * Intercepts methods with authorization annotations and validates access.
 */
@Aspect
@Component
@Slf4j
public class AuthorizationAspect {
    
    /**
     * Check role type authorization before method execution
     */
    @Before("@annotation(com.nucleusteq.isms.security.annotations.RequireRoleType)")
    public void checkRoleType(JoinPoint joinPoint) {
        AuthorizationContext context = AuthorizationContextHolder.getContextOrNull();
        
        if (context == null || !context.isAuthorized()) {
            log.warn("Authorization context not found or user not authorized");
            throw new AccessDeniedException("User not authorized");
        }
        
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequireRoleType annotation = method.getAnnotation(RequireRoleType.class);
        
        if (annotation == null) {
            return;
        }
        
        UserRoleType[] requiredRoles = annotation.value();
        UserRoleType userRole = context.getRoleType();
        
        boolean hasAccess = annotation.requireAll() 
            ? Arrays.stream(requiredRoles).allMatch(role -> role == userRole)
            : Arrays.stream(requiredRoles).anyMatch(role -> role == userRole);
        
        if (!hasAccess) {
            log.warn("User {} does not have required role. Required: {}, Actual: {}",
                    context.getUserId(), Arrays.toString(requiredRoles), userRole);
            throw new AccessDeniedException(
                "User role does not have access to this resource. Required roles: " 
                + Arrays.toString(requiredRoles)
            );
        }
        
        log.debug("Role type check passed for user {}: Role={}", context.getUserId(), userRole);
    }
    
    /**
     * Check organization access authorization before method execution
     */
    @Before("@annotation(com.nucleusteq.isms.security.annotations.RequireOrganizationAccess)")
    public void checkOrganizationAccess(JoinPoint joinPoint) {
        AuthorizationContext context = AuthorizationContextHolder.getContextOrNull();
        
        if (context == null || !context.isAuthorized()) {
            log.warn("Authorization context not found or user not authorized");
            throw new AccessDeniedException("User not authorized");
        }
        
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequireOrganizationAccess annotation = method.getAnnotation(RequireOrganizationAccess.class);
        
        if (annotation == null || !annotation.check()) {
            return;
        }
        
        // Get the organization ID from method parameters
        String orgIdParamName = annotation.orgIdParameter();
        Long targetOrgId = getParameterValue(signature, joinPoint.getArgs(), orgIdParamName, Long.class);
        
        if (targetOrgId == null) {
            log.warn("Organization ID parameter not found: {}", orgIdParamName);
            throw new AccessDeniedException("Organization ID not provided");
        }
        
        // Check if user can access this organization
        if (!context.canAccessOrganization(targetOrgId)) {
            log.warn("User {} does not have access to organization {}. User's org: {}",
                    context.getUserId(), targetOrgId, context.getOrganizationId());
            throw new AccessDeniedException(
                "You do not have access to this organization"
            );
        }
        
        log.debug("Organization access check passed for user {} on org {}", 
                context.getUserId(), targetOrgId);
    }
    
    /**
     * Check department access authorization before method execution
     */
    @Before("@annotation(com.nucleusteq.isms.security.annotations.RequireDepartmentAccess)")
    public void checkDepartmentAccess(JoinPoint joinPoint) {
        AuthorizationContext context = AuthorizationContextHolder.getContextOrNull();
        
        if (context == null || !context.isAuthorized()) {
            log.warn("Authorization context not found or user not authorized");
            throw new AccessDeniedException("User not authorized");
        }
        
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequireDepartmentAccess annotation = method.getAnnotation(RequireDepartmentAccess.class);
        
        if (annotation == null || !annotation.check()) {
            return;
        }
        
        // Get the department ID from method parameters
        String deptIdParamName = annotation.deptIdParameter();
        Long targetDeptId = getParameterValue(signature, joinPoint.getArgs(), deptIdParamName, Long.class);
        
        if (targetDeptId == null) {
            log.warn("Department ID parameter not found: {}", deptIdParamName);
            throw new AccessDeniedException("Department ID not provided");
        }
        
        // Check if user can access this department
        if (!context.canAccessDepartment(targetDeptId)) {
            log.warn("User {} does not have access to department {}. User's dept: {}",
                    context.getUserId(), targetDeptId, context.getDepartmentId());
            throw new AccessDeniedException(
                "You do not have access to this department"
            );
        }
        
        log.debug("Department access check passed for user {} on dept {}", 
                context.getUserId(), targetDeptId);
    }
    
    /**
     * Check permission authorization before method execution
     */
    @Before("@annotation(com.nucleusteq.isms.security.annotations.RequirePermission)")
    public void checkPermission(JoinPoint joinPoint) {
        AuthorizationContext context = AuthorizationContextHolder.getContextOrNull();
        
        if (context == null || !context.isAuthorized()) {
            log.warn("Authorization context not found or user not authorized");
            throw new AccessDeniedException("User not authorized");
        }
        
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequirePermission annotation = method.getAnnotation(RequirePermission.class);
        
        if (annotation == null) {
            return;
        }
        
        PermissionType[] requiredPermissions = annotation.value();
        
        boolean hasAccess = annotation.requireAll() 
            ? context.hasAllPermissions(requiredPermissions)
            : context.hasAnyPermission(requiredPermissions);
        
        if (!hasAccess) {
            log.warn("User {} does not have required permissions. Required: {}",
                    context.getUserId(), Arrays.toString(requiredPermissions));
            throw new AccessDeniedException(
                "You do not have the required permissions to access this resource. Required: " 
                + Arrays.toString(requiredPermissions)
            );
        }
        
        log.debug("Permission check passed for user {}: Permissions={}", 
                context.getUserId(), Arrays.toString(requiredPermissions));
    }
    
    /**
     * Helper method to extract parameter value by name
     */
    @SuppressWarnings("unchecked")
    private <T> T getParameterValue(MethodSignature signature, Object[] args, 
                                     String paramName, Class<T> type) {
        String[] parameterNames = signature.getParameterNames();
        for (int i = 0; i < parameterNames.length; i++) {
            if (parameterNames[i].equals(paramName)) {
                Object value = args[i];
                if (value != null && type.isInstance(value)) {
                    return (T) value;
                }
            }
        }
        return null;
    }
}