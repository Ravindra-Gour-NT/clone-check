package com.nucleusteq.isms.dto.template;

import com.nucleusteq.isms.model.ControlsLibrary;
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

    public static ControlSummaryDto from(ControlsLibrary control) {
        return ControlSummaryDto.builder()
                .id(control.getId())
                .code(control.getCode())
                .name(control.getName())
                .category(control.getCategory())
                .framework(control.getFramework())
                .description(control.getDescription())
                .build();
    }
}
