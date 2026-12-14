package com.nucleusteq.isms.dto.template;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectTemplateRequest {

    @NotBlank(message = "Template name is required")
    @Size(max = 255, message = "Template name must not exceed 255 characters")
    private String name;

    @NotBlank(message = "Framework is required")
    @Size(max = 100, message = "Framework must not exceed 100 characters")
    private String framework;

    @Size(max = 50, message = "Version must not exceed 50 characters")
    @NotBlank(message = "Version is required")
    private String version;

    @NotBlank(message = "Description is required")
    private String description;

    @Builder.Default
    private List<Long> controlLibraryIds = new ArrayList<>();
}
