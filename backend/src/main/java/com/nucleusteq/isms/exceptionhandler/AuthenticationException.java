package com.nucleusteq.isms.exceptionhandler;

import lombok.Getter;
import lombok.Setter;

/**
 * Exception thrown when authentication fails (missing JWT, invalid token, expired token, etc.).
 * 
 * Returns HTTP 401 Unauthorized status code.
 */
@Getter
@Setter
public class AuthenticationException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private String errorCode;
    private String reason;
    
    /**
     * Constructor with message only
     */
    public AuthenticationException(String message) {
        super(message);
        this.errorCode = "AUTHENTICATION_FAILED";
    }
    
    /**
     * Constructor with message and reason
     */
    public AuthenticationException(String message, String reason) {
        super(message);
        this.errorCode = "AUTHENTICATION_FAILED";
        this.reason = reason;
    }
    
    /**
     * Constructor with message, error code, and reason
     */
    public AuthenticationException(String message, String errorCode, String reason) {
        super(message);
        this.errorCode = errorCode;
        this.reason = reason;
    }
    
    /**
     * Constructor with message and cause
     */
    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "AUTHENTICATION_FAILED";
    }
}