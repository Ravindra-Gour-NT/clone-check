package com.nucleusteq.isms.security.annotations;

import java.lang.annotation.*;

/**
 * Annotation to enforce department-level access control.
 * The department ID should be provided as a method parameter.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireDepartmentAccess {
    
    /**
     * The name of the parameter that contains the department ID
     */
    String deptIdParameter() default "departmentId";
    
    /**
     * Whether to check dept access (default: true)
     */
    boolean check() default true;
}