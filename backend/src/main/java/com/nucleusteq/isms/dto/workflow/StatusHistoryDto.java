package com.nucleusteq.isms.dto.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Response DTO for an immutable StatusHistory audit entry.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatusHistoryDto {

    private Long id;
    private Long projectControlId;
    private String fromStatus;
    private String toStatus;
    private Long changedByUserId;
    private String changedByUserName;
    private OffsetDateTime changedAt;
    private String comment;
}
