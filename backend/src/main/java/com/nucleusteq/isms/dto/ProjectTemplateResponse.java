package com.nucleusteq.isms.dto;

import lombok.Builder;
import lombok.Data;
import java.time.OffsetDateTime;

@Data
@Builder
public class ProjectTemplateResponse {

    private Long id;
    private String name;
    private String framework;
    private String version;
    private Boolean isActive;
    private Integer controlCount;
    private Integer templateControlCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}