package com.nucleusteq.isms.dto.scoping;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for disabling a control during scoping.
 * Mandatory audit justification (min 10 chars) is enforced.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ControlScopingRequest {

    @NotBlank(message = "Audit reason is mandatory when disabling a control")
    @Size(min = 10, max = 1000, message = "Audit reason must be between 10 and 1000 characters")
    private String reason;
}
