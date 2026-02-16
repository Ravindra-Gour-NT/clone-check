package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.AuthResponse;
import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.service.UserService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin
public class AuthController {

    private final UserService userService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> loginUser(
            @Valid @RequestBody UserLoginRequest request
    ) {

        try {

            AuthResponse authResponse =
                    userService.authenticateUser(request);

            return ResponseEntity.ok(
                    ApiResponse.success(
                            "Login successful",
                            authResponse
                    )
            );

        } catch (IllegalArgumentException e) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(
                            "UNAUTHORIZED",
                            e.getMessage()
                    ));

        } catch (Exception e) {

            log.error("Login error", e);

            return ResponseEntity.status(
                            HttpStatus.INTERNAL_SERVER_ERROR
                    )
                    .body(ApiResponse.error(
                            "INTERNAL_SERVER_ERROR",
                            "Login failed"
                    ));
        }
    }
}