package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationSummaryResponse {

    private Long id;

    private String name;

    private String planType;

    private String status;

    private OffsetDateTime createdAt;
}