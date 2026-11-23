package com.nucleusteq.isms.dto.project;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectAllotRequest {

    @NotNull(message = "Template ID is required")
    private Long templateId;

    @JsonAlias({"name", "title"})
    @NotBlank(message = "Project name is required")
    @Size(max = 255, message = "Project name must not exceed 255 characters")
    private String projectName;

    @JsonAlias({"framework", "targetFramework"})
    private String targetFramework;

    private String description;
}
