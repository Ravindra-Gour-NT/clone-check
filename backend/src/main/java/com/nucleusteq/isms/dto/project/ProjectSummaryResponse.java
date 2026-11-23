package com.nucleusteq.isms.dto.project;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectSummaryResponse {

    private Long id;
    private String name;
    private String description;
    private Long organizationId;
    private String organizationName;
    private Long templateId;
    private String templateName;
    private String framework;
    private String status;
    private long totalControls;
    private long activeControls;
    private long disabledControls;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public String getTitle() {
        return name;
    }

    public String getTargetFramework() {
        return framework;
    }
}
