package com.nucleusteq.isms.dto.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidencePointDto {

    private Long id;
    private String type;
    private String description;
    private List<EvidenceDto> files;
}
