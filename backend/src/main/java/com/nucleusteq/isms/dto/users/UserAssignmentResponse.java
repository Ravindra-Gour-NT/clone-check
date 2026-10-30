package com.nucleusteq.isms.dto.users;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserAssignmentResponse {

    private Long mappingId;
    private Long roleId;
    private String roleName;
    private Long departmentId;
    private String departmentName;
}
