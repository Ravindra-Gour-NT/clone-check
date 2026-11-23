package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.model.Control;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ProjectTemplateRequest {

    @NotBlank(message = "Name is required")
    @Size(min = 1, max = 255, message = "Name must be between 1 and 255 characters")
    private String name;

    private String description;

    @NotBlank(message = "Framework is required")
    @Size(min = 1, max = 255, message = "Framework must be between 1 and 255 characters")
    private String framework;

    @NotBlank(message = "Version is required")
    @Size(max = 50, message = "Version must not exceed 50 characters")
    private String version;


    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;

    private List<Long> controlIds;
}