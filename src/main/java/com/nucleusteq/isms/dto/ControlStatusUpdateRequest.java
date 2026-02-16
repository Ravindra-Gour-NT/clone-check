package com.nucleusteq.isms.dto;

import lombok.Data;
import com.nucleusteq.isms.model.Control.ControlStatus;

@Data
public class ControlStatusUpdateRequest {

    private ControlStatus status;

}

