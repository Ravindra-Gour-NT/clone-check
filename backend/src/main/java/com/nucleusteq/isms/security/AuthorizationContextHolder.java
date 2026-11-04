package com.nucleusteq.isms.security;

import com.nucleusteq.isms.enums.UserRoleType;

/**
 * ThreadLocal holder for the current user's AuthorizationContext.
 * Makes context easily accessible throughout the application.
 */
public class AuthorizationContextHolder {
    
    private static final ThreadLocal<AuthorizationContext> contextHolder = 
        new ThreadLocal<>();
    
    /**
     * Set the current AuthorizationContext
     */
    public static void setContext(AuthorizationContext context) {
        contextHolder.set(context);
    }
    
    /**
     * Get the current AuthorizationContext
     */
    public static AuthorizationContext getContext() {
        AuthorizationContext context = contextHolder.get();
        if (context == null) {
            throw new IllegalStateException("AuthorizationContext not set in ThreadLocal");
        }
        return context;
    }
    
    /**
     * Get the current AuthorizationContext or null if not set
     */
    public static AuthorizationContext getContextOrNull() {
        return contextHolder.get();
    }
    
    /**
     * Get current user's ID
     */
    public static Long getCurrentUserId() {
        AuthorizationContext context = getContextOrNull();
        return context != null ? context.getUserId() : null;
    }
    
    /**
     * Get current user's organization ID
     */
    public static Long getCurrentOrganizationId() {
        AuthorizationContext context = getContextOrNull();
        return context != null ? context.getOrganizationId() : null;
    }
    
    /**
     * Get current user's department ID
     */
    public static Long getCurrentDepartmentId() {
        AuthorizationContext context = getContextOrNull();
        if (context == null || context.getDepartmentIds() == null
                || context.getDepartmentIds().size() != 1) {
            return null;
        }
        return context.getDepartmentIds().iterator().next();
    }

    public static java.util.Set<Long> getCurrentDepartmentIds() {
        AuthorizationContext context = getContextOrNull();
        return context != null ? context.getDepartmentIds() : java.util.Set.of();
    }

    public static java.util.Set<UserRoleType> getCurrentRoles() {
        AuthorizationContext context = getContextOrNull();
        return context != null && context.getRoles() != null
                ? context.getRoles()
                : java.util.Set.of();
    }

    /**
     * Get current user's role type
     */
    public static UserRoleType getCurrentRoleType() {
        AuthorizationContext context = getContextOrNull();
        if (context == null || context.getRoles() == null || context.getRoles().size() != 1) {
            return null;
        }
        return context.getRoles().iterator().next();
    }
    
    /**
     * Clear the context (typically done at request end)
     */
    public static void clearContext() {
        contextHolder.remove();
    }
}