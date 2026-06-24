package com.nucleusteq.isms.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nucleusteq.isms.model.PermissionType;
import com.nucleusteq.isms.model.UserRoleType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

/**
 * Specific error response for authorization and permission-related errors.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthorizationErrorResponse {
    
    private String timestamp;
    private int status;
    private String errorCode;
    private String message;
    
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private UserRoleType userRole;
    
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private UserRoleType requiredRole;
    
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Set<PermissionType> requiredPermissions;
    
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Set<PermissionType> userPermissions;
    
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private String resourceType;
    
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Long resourceId;
    
    private String path;
    
    /**
     * Helper method to create response with timestamp
     */
    public static AuthorizationErrorResponse.AuthorizationErrorResponseBuilder withTimestamp() {
        return AuthorizationErrorResponse.builder()
                .timestamp(Instant.now().toString());
    }
}