package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectEvidencePointDto {
    private Long id;
    private String type;
    private String description;
    private Integer sortOrder;
    private List<ProjectEvidenceFileDto> attachments;
}
