package com.nucleusteq.isms.exceptionhandler;

import lombok.Getter;
import lombok.Setter;

/**
 * Exception thrown when a user tries to access a resource outside their scope
 * (different organization, department, or project).
 * 
 * Returns HTTP 403 Forbidden status code.
 */
@Getter
@Setter
public class UnauthorizedAccessException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private String errorCode;
    private String resourceType;
    private Long resourceId;
    private Long userOrganizationId;
    private Long userDepartmentId;
    
    /**
     * Constructor with message only
     */
    public UnauthorizedAccessException(String message) {
        super(message);
        this.errorCode = "UNAUTHORIZED_ACCESS";
    }
    
    /**
     * Constructor with message and resource details
     */
    public UnauthorizedAccessException(String message, String resourceType, Long resourceId) {
        super(message);
        this.errorCode = "UNAUTHORIZED_ACCESS";
        this.resourceType = resourceType;
        this.resourceId = resourceId;
    }
    
    /**
     * Constructor with all scope details
     */
    public UnauthorizedAccessException(
            String message,
            String resourceType,
            Long resourceId,
            Long userOrganizationId,
            Long userDepartmentId) {
        super(message);
        this.errorCode = "UNAUTHORIZED_ACCESS";
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.userOrganizationId = userOrganizationId;
        this.userDepartmentId = userDepartmentId;
    }
}