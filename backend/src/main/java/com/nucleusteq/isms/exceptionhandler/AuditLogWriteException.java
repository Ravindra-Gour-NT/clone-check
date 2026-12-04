package com.nucleusteq.isms.exceptionhandler;

public class AuditLogWriteException extends RuntimeException {

    public AuditLogWriteException(String message, Throwable cause) {
        super(message, cause);
    }
}
