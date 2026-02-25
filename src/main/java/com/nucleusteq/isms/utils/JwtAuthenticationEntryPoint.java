package com.nucleusteq.isms.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nucleusteq.isms.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

@Component
@Slf4j
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {

        log.error("Authentication error: {}", authException.getMessage());

        response.setContentType("application/json;charset=UTF-8");

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

        ApiResponse<Object> apiResponse = ApiResponse.builder()
                .success(false)
                .error("UNAUTHORIZED")
                .message("Authentication token is missing or invalid")
                .timestamp(Instant.now())
                .build();

        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

        response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
    }
}