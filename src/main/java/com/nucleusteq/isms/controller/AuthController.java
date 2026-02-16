package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.AuthResponse;
import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.service.UserService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin
public class AuthController {

    private final UserService userService;

    /** Login: validates request, authenticates user, returns JWT in ApiResponse. Errors handled by {@link com.nucleusteq.isms.exceptionhandler.GlobalExceptionHandler}. */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> loginUser(
            @Valid @RequestBody UserLoginRequest request
    ) {
        AuthResponse authResponse = userService.authenticateUser(request);
        return ResponseEntity.ok(
                ApiResponse.success("Login successful", authResponse)
        );
    }
}