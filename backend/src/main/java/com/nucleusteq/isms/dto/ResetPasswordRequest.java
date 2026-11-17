package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import com.nucleusteq.isms.validation.StrongPassword;

@Data
public class ResetPasswordRequest {

    @NotBlank(message = "Token is required")
    private String token;

    @NotBlank(message = "New password is required")
    @StrongPassword
    private String newPassword;

    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;
}