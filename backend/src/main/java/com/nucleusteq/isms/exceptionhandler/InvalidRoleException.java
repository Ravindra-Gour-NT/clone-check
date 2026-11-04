package com.nucleusteq.isms.exceptionhandler;

import com.nucleusteq.isms.enums.UserRoleType;
import lombok.Getter;
import lombok.Setter;

/**
 * Exception thrown when a user's role is invalid or insufficient for an operation.
 * 
 * Returns HTTP 403 Forbidden status code.
 */
@Getter
@Setter
public class InvalidRoleException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private String errorCode;
    private UserRoleType requiredRole;
    private UserRoleType userRole;
    
    /**
     * Constructor with message only
     */
    public InvalidRoleException(String message) {
        super(message);
        this.errorCode = "INVALID_ROLE";
    }
    
    /**
     * Constructor with message and required role
     */
    public InvalidRoleException(String message, UserRoleType requiredRole) {
        super(message);
        this.errorCode = "INVALID_ROLE";
        this.requiredRole = requiredRole;
    }
    
    /**
     * Constructor with all details
     */
    public InvalidRoleException(String message, UserRoleType requiredRole, UserRoleType userRole) {
        super(message);
        this.errorCode = "INVALID_ROLE";
        this.requiredRole = requiredRole;
        this.userRole = userRole;
    }
}