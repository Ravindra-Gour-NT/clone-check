package com.nucleusteq.isms.dto.template;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ControlSummaryDto {

    private Long id;
    private String code;
    private String name;
    private String category;
    private String framework;
    private String description;
}
