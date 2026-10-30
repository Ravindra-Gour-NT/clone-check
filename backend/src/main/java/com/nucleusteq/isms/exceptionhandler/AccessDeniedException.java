package com.nucleusteq.isms.exceptionhandler;

import lombok.Getter;
import lombok.Setter;

/**
 * Exception thrown when a user attempts to access resources or perform actions
 * they don't have authorization for.
 * 
 * Returns HTTP 403 Forbidden status code.
 */
@Getter
@Setter
public class AccessDeniedException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private String errorCode;
    private String details;
    
    /**
     * Constructor with message only
     */
    public AccessDeniedException(String message) {
        super(message);
        this.errorCode = "ACCESS_DENIED";
    }
    
    /**
     * Constructor with message and error code
     */
    public AccessDeniedException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }
    
    /**
     * Constructor with message, error code, and details
     */
    public AccessDeniedException(String message, String errorCode, String details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }
    
    /**
     * Constructor with message and cause
     */
    public AccessDeniedException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "ACCESS_DENIED";
    }
}