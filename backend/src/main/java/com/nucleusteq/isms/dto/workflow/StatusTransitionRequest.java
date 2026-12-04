package com.nucleusteq.isms.dto.workflow;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Generic request DTO for FSM state transitions (accept, reject, start-progress, etc.).
 * Note: For reject/gap transitions, the service enforces non-blank comment.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatusTransitionRequest {

    @Size(max = 2000, message = "Comment must not exceed 2000 characters")
    private String comment;
}
