package com.nucleusteq.isms.dto.template;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectTemplateDetailResponse {

    private Long id;
    private String name;
    private String framework;
    private String version;
    private String description;
    private Boolean isActive;
    private int controlCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    @Builder.Default
    private List<ControlSummaryDto> controls = new ArrayList<>();
}
