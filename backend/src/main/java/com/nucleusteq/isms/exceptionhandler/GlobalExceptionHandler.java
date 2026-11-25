package com.nucleusteq.isms.exceptionhandler;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.AuthorizationErrorResponse;
import com.nucleusteq.isms.dto.ErrorDetails;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpServletRequest;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.UUID;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * Handles validation failures from @Valid on request body (e.g. blank email, invalid format).
     * Returns 400 Bad Request with field-level error messages.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));

        log.warn("Validation failed: {}", message);

        Map<String, Object> details = new HashMap<>();
        details.put("fieldErrors", fieldErrors);
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.BAD_REQUEST.value())
                .errorCode("VALIDATION_ERROR")
                .message(message)
                .description("One or more validation errors occurred")
                .details(details)
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("VALIDATION_ERROR", errorDetails));
    }

    /**
     * Handles AccessDeniedException - user lacks required permissions/authorization.
     * Returns 403 Forbidden with detailed authorization context.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request
    ) {
        log.warn("Access denied: {} - {}", ex.getErrorCode(), ex.getMessage());

        AuthorizationErrorResponse errorResponse = AuthorizationErrorResponse.withTimestamp()
                .status(HttpStatus.FORBIDDEN.value())
                .errorCode(ex.getErrorCode())
                .message(ex.getMessage())
                .path(request.getRequestURI())
                .build();

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.authErrorResponse(ex.getErrorCode(), errorResponse));
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleSpringAccessDenied(
            org.springframework.security.access.AccessDeniedException ex,
            HttpServletRequest request
    ) {
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.FORBIDDEN.value())
                .errorCode("ACCESS_DENIED")
                .message("You do not have permission to perform this operation")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error("ACCESS_DENIED", errorDetails));
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiResponse<Object>> handleDuplicateResource(
            DuplicateResourceException ex,
            HttpServletRequest request
    ) {
        log.warn("Duplicate resource rejected: operation=user-management");
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.CONFLICT.value())
                .errorCode("DUPLICATE_RESOURCE")
                .message(ex.getMessage())
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error("DUPLICATE_RESOURCE", errorDetails));
    }

    @ExceptionHandler(InvalidAssignmentException.class)
    public ResponseEntity<ApiResponse<Object>> handleInvalidAssignment(
            InvalidAssignmentException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid role assignment request: operation=user-management");
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.BAD_REQUEST.value())
                .errorCode("INVALID_ASSIGNMENT")
                .message(ex.getMessage())
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("INVALID_ASSIGNMENT", errorDetails));
    }

    /**
     * Handles InsufficientPermissionException - user doesn't have required permissions.
     * Returns 403 Forbidden with permission details.
     */
    @ExceptionHandler(InsufficientPermissionException.class)
    public ResponseEntity<ApiResponse<Object>> handleInsufficientPermission(
            InsufficientPermissionException ex,
            HttpServletRequest request
    ) {
        log.warn("Insufficient permissions: {} - {}", ex.getErrorCode(), ex.getMessage());

        AuthorizationErrorResponse errorResponse = AuthorizationErrorResponse.withTimestamp()
                .status(HttpStatus.FORBIDDEN.value())
                .errorCode(ex.getErrorCode())
                .message(ex.getMessage())
                .requiredPermissions(ex.getRequiredPermissions())
                .userPermissions(ex.getUserPermissions())
                .path(request.getRequestURI())
                .build();

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.authErrorResponse(ex.getErrorCode(), errorResponse));
    }

    /**
     * Handles InvalidRoleException - user role is invalid or insufficient.
     * Returns 403 Forbidden with role information.
     */
    @ExceptionHandler(InvalidRoleException.class)
    public ResponseEntity<ApiResponse<Object>> handleInvalidRole(
            InvalidRoleException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid role: {} - {}. Required: {}, User: {}",
                ex.getErrorCode(),
                ex.getMessage(),
                ex.getRequiredRole(),
                ex.getUserRole());

        AuthorizationErrorResponse errorResponse = AuthorizationErrorResponse.withTimestamp()
                .status(HttpStatus.FORBIDDEN.value())
                .errorCode(ex.getErrorCode())
                .message(ex.getMessage())
                .requiredRole(ex.getRequiredRole())
                .userRole(ex.getUserRole())
                .path(request.getRequestURI())
                .build();

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.authErrorResponse(ex.getErrorCode(), errorResponse));
    }

    /**
     * Handles UnauthorizedAccessException - user trying to access resource outside their scope.
     * Returns 403 Forbidden with resource and scope information.
     */
    @ExceptionHandler(UnauthorizedAccessException.class)
    public ResponseEntity<ApiResponse<Object>> handleUnauthorizedAccess(
            UnauthorizedAccessException ex,
            HttpServletRequest request
    ) {
        log.warn("Unauthorized access to {} (ID: {}): {}",
                ex.getResourceType(),
                ex.getResourceId(),
                ex.getMessage());

        AuthorizationErrorResponse errorResponse = AuthorizationErrorResponse.withTimestamp()
                .status(HttpStatus.FORBIDDEN.value())
                .errorCode(ex.getErrorCode())
                .message(ex.getMessage())
                .resourceType(ex.getResourceType())
                .resourceId(ex.getResourceId())
                .path(request.getRequestURI())
                .build();

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.authErrorResponse(ex.getErrorCode(), errorResponse));
    }

    /**
     * Handles AuthenticationException - JWT validation failed or authentication missing.
     * Returns 401 Unauthorized.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Object>> handleAuthenticationException(
            AuthenticationException ex,
            HttpServletRequest request
    ) {
        log.warn("Authentication failed: {} - {}", ex.getErrorCode(), ex.getMessage());

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.UNAUTHORIZED.value())
                .errorCode(ex.getErrorCode())
                .message(ex.getMessage())
                .description(ex.getReason() != null ? ex.getReason() : "Authentication failed")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ex.getErrorCode(), errorDetails));
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    public ResponseEntity<ApiResponse<Object>> handleSpringAuthenticationException(
            org.springframework.security.core.AuthenticationException ex,
            HttpServletRequest request
    ) {
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.UNAUTHORIZED.value())
                .errorCode("AUTHENTICATION_FAILED")
                .message("Authentication failed")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("AUTHENTICATION_FAILED", errorDetails));
    }

    /**
     * Handles illegal argument (e.g. invalid credentials, not found by id).
     * Login auth failures ("Invalid email or password") return 401; others return 400.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalArgument(
            IllegalArgumentException ex,
            HttpServletRequest request
    ) {
        // Login flow uses this message for bad credentials; treat as 401 Unauthorized
        if ("Invalid email or password".equals(ex.getMessage())) {
            log.warn("Authentication failed: invalid credentials");

            ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                    .status(HttpStatus.UNAUTHORIZED.value())
                    .errorCode("UNAUTHORIZED")
                    .message(ex.getMessage())
                    .path(request.getRequestURI())
                    .traceId(generateTraceId())
                    .build();

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("UNAUTHORIZED", errorDetails));
        }

        log.warn("Bad request: {}", ex.getMessage());

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.BAD_REQUEST.value())
                .errorCode("BAD_REQUEST")
                .message(ex.getMessage())
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("BAD_REQUEST", errorDetails));
    }

    /** Another user changed the same record first (JPA @Version, edge case #30). */
    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Object>> handleOptimisticLock(
            org.springframework.orm.ObjectOptimisticLockingFailureException ex,
            HttpServletRequest request
    ) {
        log.warn("Concurrent update rejected on {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.CONFLICT.value())
                .errorCode("CONFLICT")
                .message("This item was changed by someone else. Refresh and try again.")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error("CONFLICT", errorDetails));
    }

    /**
     * Client mistakes that the catch-all handler used to report as 500:
     * missing query parameter / multipart part -> 400, wrong HTTP method -> 405.
     */
    @ExceptionHandler({
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class
    })
    public ResponseEntity<ApiResponse<Object>> handleMissingRequestPart(Exception ex, HttpServletRequest request) {
        return clientError(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage(), request);
    }

    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodNotSupported(
            org.springframework.web.HttpRequestMethodNotSupportedException ex,
            HttpServletRequest request
    ) {
        return clientError(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", ex.getMessage(), request);
    }

    private ResponseEntity<ApiResponse<Object>> clientError(
            HttpStatus status, String code, String message, HttpServletRequest request) {
        log.warn("{} on {}: {}", code, request.getRequestURI(), message);
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(status.value())
                .errorCode(code)
                .message(message)
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(status).body(ApiResponse.error(code, errorDetails));
    }

    /** Upload larger than spring.servlet.multipart.max-file-size. */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Object>> handleMaxUploadSize(
            org.springframework.web.multipart.MaxUploadSizeExceededException ex,
            HttpServletRequest request
    ) {
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.PAYLOAD_TOO_LARGE.value())
                .errorCode("PAYLOAD_TOO_LARGE")
                .message("File size exceeds the upload limit")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ApiResponse.error("PAYLOAD_TOO_LARGE", errorDetails));
    }

    /**
     * Missing or malformed JSON body (e.g. a reject call without its required comment body).
     * Previously fell through to the generic handler and returned 500.
     */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> handleUnreadableBody(
            org.springframework.http.converter.HttpMessageNotReadableException ex,
            HttpServletRequest request
    ) {
        log.warn("Unreadable request body on {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.BAD_REQUEST.value())
                .errorCode("BAD_REQUEST")
                .message("Request body is missing or is not valid JSON")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("BAD_REQUEST", errorDetails));
    }

    /**
     * Handles resource not found (e.g. entity not found, invalid file type).
     * Returns 404 with the exception message so the client can display it.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request
    ) {
        log.warn("Resource not found: {}", ex.getMessage());

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.NOT_FOUND.value())
                .errorCode("NOT_FOUND")
                .message(ex.getMessage())
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("NOT_FOUND", errorDetails));
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNoResourceFound(
            org.springframework.web.servlet.resource.NoResourceFoundException ex,
            HttpServletRequest request
    ) {
        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.NOT_FOUND.value())
                .errorCode("NOT_FOUND")
                .message("The requested endpoint was not found")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("NOT_FOUND", errorDetails));
    }

    /**
     * Handles database constraint violations (unique constraint, foreign key, etc.).
     * Returns 409 Conflict.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Object>> handleDataIntegrityViolation(
            DataIntegrityViolationException ex,
            HttpServletRequest request
    ) {
        log.warn("Database constraint violation: {}", ex.getMessage());

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.CONFLICT.value())
                .errorCode("DATA_INTEGRITY_ERROR")
                .message("Operation failed due to data constraint violation")
                .description("This record is referenced by other data or violates uniqueness constraints")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiResponse.error("DATA_INTEGRITY_ERROR", errorDetails));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Object>> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request
    ) {
        String message = "Invalid value for parameter '" + ex.getName() + "'";
        if (ex.getRequiredType() != null) {
            message += "; expected " + ex.getRequiredType().getSimpleName();
        }

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.BAD_REQUEST.value())
                .errorCode("INVALID_PARAMETER")
                .message(message)
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("INVALID_PARAMETER", errorDetails));
    }

    /**
     * Handles Spring's ResponseStatusException.
     * Returns appropriate HTTP status with error message.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiResponse<Object>> handleResponseStatusException(
            ResponseStatusException ex,
            HttpServletRequest request
    ) {
        log.warn("Response status exception: {} - {}", ex.getStatusCode(), ex.getReason());

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(ex.getStatusCode().value())
                .errorCode("ERROR")
                .message(ex.getReason() != null ? ex.getReason() : "An error occurred")
                .path(request.getRequestURI())
                .traceId(generateTraceId())
                .build();

        return ResponseEntity
                .status(ex.getStatusCode())
                .body(ApiResponse.error("ERROR", errorDetails));
    }

    /**
     * Fallback for any unhandled exception. Returns 500 with a generic message;
     * full stack trace is logged but not exposed in the response.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleException(
            Exception ex,
            HttpServletRequest request
    ) {
        String traceId = generateTraceId();
        log.error("Unexpected error (traceId: {})", traceId, ex);

        ErrorDetails errorDetails = ErrorDetails.withTimestamp()
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .errorCode("INTERNAL_SERVER_ERROR")
                .message("An unexpected error occurred")
                .description("Please contact support with the trace ID")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("INTERNAL_SERVER_ERROR", errorDetails));
    }

    /**
     * Generate unique trace ID for error tracking
     */
    private String generateTraceId() {
        return "TRACE-" + UUID.randomUUID().toString();
    }
}