package com.nucleusteq.isms.dto.project;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Response DTO for a Project.
 * - templateId / templateName are nullable (null for custom projects).
 * - totalControls counts all project_controls entries for this project.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectResponse {

    private Long id;

    // Organization
    private Long organizationId;
    private String organizationName;

    // Template (nullable for custom projects)
    private Long templateId;
    private String templateName;

    // Core fields
    private String name;
    private String description;
    private String targetFramework;
    private String status;

    // Control counts
    private long totalControls;
    private long activeControls;    // is_disabled = false
    private long disabledControls;  // is_disabled = true

    // Creator
    private Long createdByUserId;
    private String createdByUserName;

    // Timestamps
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
