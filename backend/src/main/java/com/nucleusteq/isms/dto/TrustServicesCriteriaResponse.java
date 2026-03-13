package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.model.TrustServicesCriteria.StatusEnum;
import lombok.Builder;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustServicesCriteriaResponse {

    private Long id;

    private Long policyId;

    private String name;

    private String description;

    private StatusEnum status;

    private Long mappedControlCount;

    private Long createdBy;

    private LocalDateTime createdAt;

    private Long updatedBy;

    private LocalDateTime updatedAt;
}