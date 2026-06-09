package com.nucleusteq.isms.dto;

import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@Builder
public class OrganizationResponseDto {

    private Long id;
    private String name;
    private String planType;
    private String status;
    private Integer userCount;
    private Integer departmentCount;
    private Integer projectCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}