package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignUserRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Organization ID is required")
    private Long organizationId;
}