package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.enums.UserRole;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponse {

    private String token;

    private Long expiresIn;

    private Long userId;

    private Long organizationId;

    private String organizationName;

    private String email;

    private String firstName;

    private String lastName;

    private UserRole role;
}