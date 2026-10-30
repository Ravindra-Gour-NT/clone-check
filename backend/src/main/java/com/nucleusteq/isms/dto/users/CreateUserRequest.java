package com.nucleusteq.isms.dto.users;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateUserRequest {

    @NotBlank(message = "First name is required")
    @Size(max = 100)
    private String firstName;

    @Size(max = 100)
    private String middleName;

    @NotBlank(message = "Last name is required")
    @Size(max = 100)
    private String lastName;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Size(max = 255)
    private String email;

    @Positive(message = "Role ID must be positive")
    private Long roleId;

    @Size(max = 100)
    private String roleName;

    @Positive(message = "Department ID must be positive")
    private Long departmentId;

    @JsonIgnore
    @AssertTrue(message = "A positive roleId is required")
    public boolean isRoleSelectionValid() {
        return roleId != null || (roleName != null && !roleName.isBlank());
    }
}
