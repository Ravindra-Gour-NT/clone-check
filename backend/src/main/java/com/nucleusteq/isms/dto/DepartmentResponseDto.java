package com.nucleusteq.isms.dto;

import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@Builder
public class DepartmentResponseDto {

    private Long id;

    private Long organizationId;
    private String organizationName;

    private String name;

    private boolean global;
    private Boolean active;

    private Long headUserId;
    private String headUserName;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}