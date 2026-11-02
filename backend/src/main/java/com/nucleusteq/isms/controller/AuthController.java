package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.ApiResponse;
import com.nucleusteq.isms.dto.AuthResponse;
import com.nucleusteq.isms.dto.ForgotPasswordRequest;
import com.nucleusteq.isms.dto.ResetPasswordRequest;
import com.nucleusteq.isms.dto.UserLoginRequest;
import com.nucleusteq.isms.service.PasswordResetService;
import com.nucleusteq.isms.service.UserService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/auth", "/api/v1/auth"})
@RequiredArgsConstructor
@Slf4j
@CrossOrigin
public class AuthController {

    private final UserService userService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> loginUser(
            @Valid @RequestBody UserLoginRequest request
    ) {
        AuthResponse authResponse = userService.authenticateUser(request);
        return ResponseEntity.ok(
                ApiResponse.success("Login successful", authResponse)
        );
    }


    /**
     * Accepts a registered email address, generates a one-time reset token,
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        passwordResetService.processForgotPassword(request);
        return ResponseEntity.ok(
                ApiResponse.success("Password reset link has been sent to your email", null)
        );
    }

    /**
     * Validates the one-time token from the email link
     */
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        passwordResetService.processResetPassword(request);
        return ResponseEntity.ok(
                ApiResponse.success("Password updated successfully", null)
        );
    }
}
