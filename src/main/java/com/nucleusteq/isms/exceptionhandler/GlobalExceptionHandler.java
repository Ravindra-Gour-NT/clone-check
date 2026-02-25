package com.nucleusteq.isms.exceptionhandler;

import com.nucleusteq.isms.dto.ApiResponse;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // Handle IllegalArgumentException (Login failure)
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalArgumentException(
            IllegalArgumentException ex
    ) {

        log.error("IllegalArgumentException: {}", ex.getMessage());

        ApiResponse<Object> response =
                ApiResponse.builder()
                        .success(false)
                        .error("UNAUTHORIZED")
                        .message(ex.getMessage())
                        .timestamp(Instant.now())
                        .build();

        return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
    }

    // Handle validation errors
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleValidationException(
            MethodArgumentNotValidException ex
    ) {

        String message =
                ex.getBindingResult()
                        .getFieldError()
                        .getDefaultMessage();

        ApiResponse<Object> response =
                ApiResponse.builder()
                        .success(false)
                        .error("VALIDATION_ERROR")
                        .message(message)
                        .timestamp(Instant.now())
                        .build();

        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    // Handle all other exceptions
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleGlobalException(
            Exception ex
    ) {

        log.error("Unhandled exception", ex);

        ApiResponse<Object> response =
                ApiResponse.builder()
                        .success(false)
                        .error("INTERNAL_SERVER_ERROR")
                        .message("Something went wrong")
                        .timestamp(Instant.now())
                        .build();

        return new ResponseEntity<>(
                response,
                HttpStatus.INTERNAL_SERVER_ERROR
        );
    }
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleResourceNotFound(
            ResourceNotFoundException ex
    ) {

        ApiResponse<Object> response =
                ApiResponse.builder()
                        .success(false)
                        .error("NOT_FOUND")
                        .message(ex.getMessage())
                        .timestamp(Instant.now())
                        .build();

        return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
    }

}