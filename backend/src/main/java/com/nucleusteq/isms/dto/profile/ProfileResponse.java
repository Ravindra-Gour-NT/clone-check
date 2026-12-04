package com.nucleusteq.isms.dto.profile;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class ProfileResponse {

    private Long userId;
    private String firstName;
    private String middleName;
    private String lastName;
    private String fullName;
    private String email;
    private Boolean active;
    private Instant createdAt;
    private Long organizationId;
    private String organizationName;
    private List<RoleAssignment> roleAssignments;

    @Data
    @Builder
    public static class RoleAssignment {

        private String role;
        private Long departmentId;
        private String departmentName;
    }
}