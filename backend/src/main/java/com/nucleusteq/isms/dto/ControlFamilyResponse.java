package com.nucleusteq.isms.dto;


import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Builder
public class ControlFamilyResponse {

    private Long controlFamilyId;
    private Long policyId;
    private String name;
    private String description;
    private String status;
    private Integer mappedControlCount;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
}