package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.model.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserDto {
    private Long userId;
    private String firstName;
    private String middleName;
    private String lastName;
    private String email;
    private UserRole role;
    private Instant createdAt;
}