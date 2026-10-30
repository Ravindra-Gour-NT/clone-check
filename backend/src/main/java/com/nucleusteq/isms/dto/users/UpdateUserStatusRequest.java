package com.nucleusteq.isms.dto.users;

import com.nucleusteq.isms.enums.Status;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateUserStatusRequest {

    @NotNull(message = "Status is required")
    private Status status;
}
