package com.nucleusteq.isms.dto;

import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@Builder
public class ProjectResponseDto {

    private Long id;

    private Long organizationId;
    private String organizationName;

    private Long templateId;
    private String templateName;

    private String name;
    private String status;

    private Long createdByUserId;
    private String createdByUserName;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    private Integer projectControlCount;
}