package com.nucleusteq.isms.security.annotations;

import com.nucleusteq.isms.model.UserRoleType;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRoleType {
    
    /**
     * The role types required to access this method
     */
    UserRoleType[] value();
    
    /**
     * If true, user must have ALL specified roles. If false, ANY role is sufficient.
     */
    boolean requireAll() default false;
}