package com.nucleusteq.isms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ControlDeleteRequest {
    /** Reason for deletion (required for audit when deleting from UI). */
    private String reason;
}
