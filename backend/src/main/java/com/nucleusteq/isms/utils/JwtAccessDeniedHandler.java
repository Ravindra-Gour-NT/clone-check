package com.nucleusteq.isms.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.ErrorDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

@Component
@Slf4j
public class JwtAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {

        ErrorDetails errorDetails = ErrorDetails.builder()
                .errorCode("FORBIDDEN")
                .message("You do not have permission to perform this action")
                .build();

        log.error("Access denied: {}", accessDeniedException.getMessage());

        response.setContentType("application/json;charset=UTF-8");

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);

        ApiResponse<Object> apiResponse = ApiResponse.builder()
                .success(false)
                .error(errorDetails)
                .timestamp(Instant.now())
                .build();

        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

        response.getWriter()
                .write(mapper.writeValueAsString(apiResponse));
    }
}