package com.nucleusteq.isms.dto.users;

import com.nucleusteq.isms.enums.Status;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateUserStatusRequest {

    @NotNull(message = "Status is required")
    private Status status;

    @Size(max = 1000, message = "Reason cannot exceed 1000 characters")
    private String reason;
}
