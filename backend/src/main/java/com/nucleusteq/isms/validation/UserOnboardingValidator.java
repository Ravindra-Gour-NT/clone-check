
package com.nucleusteq.isms.validation;

import com.nucleusteq.isms.dto.users.CreateUserRequest;
import org.springframework.stereotype.Component;

@Component
public class UserOnboardingValidator {

    public void validate(CreateUserRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("User onboarding request cannot be null");
        }
        if (request.getDepartmentId() != null
                && request.getDepartmentId() <= 0) {
            throw new IllegalArgumentException(
                    "Department ID must be a positive number.");
        }

        if (request.getRoleName() != null
                && request.getRoleName().isBlank()) {
            throw new IllegalArgumentException("Role name cannot be empty.");
        }
    }
}