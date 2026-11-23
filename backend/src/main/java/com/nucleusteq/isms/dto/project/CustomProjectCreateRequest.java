package com.nucleusteq.isms.dto.project;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomProjectCreateRequest {

    @JsonAlias({"title", "projectName"})
    @NotBlank(message = "Project name is required")
    @Size(max = 255, message = "Project name must not exceed 255 characters")
    private String name;

    @JsonAlias({"framework"})
    @NotBlank(message = "Target framework is required")
    @Size(max = 100, message = "Target framework must not exceed 100 characters")
    private String targetFramework;

    private String description;
}
