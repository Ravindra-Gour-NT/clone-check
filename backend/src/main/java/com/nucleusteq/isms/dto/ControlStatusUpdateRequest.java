package com.nucleusteq.isms.dto;

import com.nucleusteq.isms.model.Control;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
public class ControlStatusUpdateRequest {
    @NotNull(message = "Status is required")
    private Control.ControlStatus status;

    @NotBlank(message = "Reason is required")
    private String reason;
}

