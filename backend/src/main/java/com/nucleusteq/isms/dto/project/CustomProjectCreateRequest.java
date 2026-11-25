package com.nucleusteq.isms.dto.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for creating a custom (template-free) project.
 * Org Admin → creates a project without any template; controls are added separately.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomProjectCreateRequest {

    @NotBlank(message = "Project name is required")
    @Size(min = 2, max = 255, message = "Project name must be between 2 and 255 characters")
    private String name;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @NotBlank(message = "Target framework is required")
    @Size(max = 100, message = "Target framework must not exceed 100 characters")
    private String targetFramework;
}
