package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.model.TrustServicesCriteria.StatusEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class TrustServicesCriteriaResponse {

    private Long id;

    private Long policyId;

    private String name;

    private String description;

    private StatusEnum status;

    private Long createdBy;

    private LocalDateTime createdAt;

    private Long updatedBy;

    private LocalDateTime updatedAt;
}