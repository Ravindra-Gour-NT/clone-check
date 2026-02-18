package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.model.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponse {
    private String token;
    private Long expiresIn;
    private Long userId;
    private String email;
    private String firstName;
    private String lastName;
    private UserRole role;
}