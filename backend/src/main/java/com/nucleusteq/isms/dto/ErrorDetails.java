package com.nucleusteq.isms.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

/**
 * Comprehensive error response DTO with all error context information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorDetails {
    
    private String timestamp;
    private int status;
    private String errorCode;
    private String message;
    private String description;
    private String resourceType;
    private Long resourceId;
    private Map<String, Object> details;
    private String path;
    private String traceId;
    
    /**
     * Helper method to create error details with timestamp
     */
    public static ErrorDetails.ErrorDetailsBuilder withTimestamp() {
        return ErrorDetails.builder()
                .timestamp(Instant.now().toString());
    }
}