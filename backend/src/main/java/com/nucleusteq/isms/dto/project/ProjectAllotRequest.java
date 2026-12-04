package com.nucleusteq.isms.dto.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for allotting (assigning) a project template to an organization.
 * Portal Admin → creates a project by deep-cloning all template controls into project_controls.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectAllotRequest {

    @NotNull(message = "Template ID is required")
    private Long templateId;

    @NotBlank(message = "Project name is required")
    @Size(min = 2, max = 255, message = "Project name must be between 2 and 255 characters")
    private String name;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;
}
