package com.nucleusteq.isms.exceptionhandler;

import com.nucleusteq.isms.enums.PermissionType;
import lombok.Getter;
import lombok.Setter;

import java.util.Set;

/**
 * Exception thrown when a user lacks specific permissions required for an operation.
 * 
 * Returns HTTP 403 Forbidden status code.
 */
@Getter
@Setter
public class InsufficientPermissionException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private String errorCode;
    private Set<PermissionType> requiredPermissions;
    private Set<PermissionType> userPermissions;
    
    /**
     * Constructor with message and required permissions
     */
    public InsufficientPermissionException(String message, Set<PermissionType> requiredPermissions) {
        super(message);
        this.errorCode = "INSUFFICIENT_PERMISSION";
        this.requiredPermissions = requiredPermissions;
    }
    
    /**
     * Constructor with all details
     */
    public InsufficientPermissionException(
            String message, 
            String errorCode, 
            Set<PermissionType> requiredPermissions,
            Set<PermissionType> userPermissions) {
        super(message);
        this.errorCode = errorCode;
        this.requiredPermissions = requiredPermissions;
        this.userPermissions = userPermissions;
    }
    
    /**
     * Constructor with message only
     */
    public InsufficientPermissionException(String message) {
        super(message);
        this.errorCode = "INSUFFICIENT_PERMISSION";
    }
}