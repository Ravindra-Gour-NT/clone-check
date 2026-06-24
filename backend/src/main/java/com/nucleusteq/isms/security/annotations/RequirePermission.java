package com.nucleusteq.isms.security.annotations;

import com.nucleusteq.isms.model.PermissionType;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {
    
    /**
     * The permissions required to access this method
     */
    PermissionType[] value();
    
    /**
     * If true, user must have ALL specified permissions. If false, ANY permission is sufficient.
     */
    boolean requireAll() default false;
}