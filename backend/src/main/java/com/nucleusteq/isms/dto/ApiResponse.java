package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.units.qual.A;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiResponse<T> {

    private boolean success;

    private String message;

    private T data;

    private ErrorDetails error;

    private AuthorizationErrorResponse authorizationErrorResponse;

    private Instant timestamp;

    public static <T> ApiResponse<T> success(String message, T data) {

        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .timestamp(Instant.now())
                .build();
    }

    public static <T> ApiResponse<T> error(String message, ErrorDetails error) {

        return ApiResponse.<T>builder()
                .success(false)
                .error(error)
                .message(message)
                .timestamp(Instant.now())
                .build();
    }

    public static <T> ApiResponse<T> authErrorResponse(String message, AuthorizationErrorResponse authorizationErrorResponse) {

        return ApiResponse.<T>builder()
                .success(false)
                .authorizationErrorResponse(authorizationErrorResponse)
                .message(message)
                .timestamp(Instant.now())
                .build();
    }

}