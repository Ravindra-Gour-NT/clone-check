package com.nucleusteq.isms.security.annotations;

import java.lang.annotation.*;

/**
 * Annotation to enforce organization-level access control.
 * The organization ID should be provided as a method parameter.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireOrganizationAccess {
    
    /**
     * The name of the parameter that contains the organization ID
     */
    String orgIdParameter() default "organizationId";
    
    /**
     * Whether to check org access (default: true)
     */
    boolean check() default true;
}