package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProjectControlScopeRequest {

    @NotNull(message = "Disabled state is required")
    private Boolean isDisabled;

    @Size(max = 2000, message = "Reason cannot exceed 2000 characters")
    private String reason;

    @AssertTrue(message = "A reason is required when disabling a control")
    public boolean isReasonProvidedWhenDisabling() {
        return !Boolean.TRUE.equals(isDisabled)
                || (reason != null && !reason.isBlank());
    }
}
