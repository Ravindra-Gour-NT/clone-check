package com.nucleusteq.isms.dto.users;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder(toBuilder = true)
public class UserResponse {

    private Long userId;

    private String firstName;
    private String middleName;
    private String lastName;

    private String email;
    private Long organizationId;
    private Boolean isActive;
    private String status;
    private Boolean statusChangeAllowed;
    private Boolean roleAssignmentAllowed;
    private List<String> roles;
    private List<UserAssignmentResponse> assignments;
    private List<RoleAssignmentResponse> roleAssignments;

    @Data
    @Builder
    public static class RoleAssignmentResponse {
        private Long roleId;
        private String roleName;
        private List<DepartmentAssignmentResponse> departments;
    }

    @Data
    @Builder
    public static class DepartmentAssignmentResponse {
        private Long id;
        private String name;
    }

}
