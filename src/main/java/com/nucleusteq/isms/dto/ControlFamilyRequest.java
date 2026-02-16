package com.nucleusteq.isms.dto;

import lombok.Data;

@Data
public class ControlFamilyRequest {

    private Long policyId;
    private String name;
    private String description;
}
