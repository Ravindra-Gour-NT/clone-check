
package com.nucleusteq.isms.validation;

import com.nucleusteq.isms.dto.users.CreateUserRequest;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

@Component
public class UserOnboardingValidator implements Validator {

    @Override
    public boolean supports(Class<?> clazz) {
        return CreateUserRequest.class.isAssignableFrom(clazz);
    }

    @Override
    public void validate(Object target, Errors errors) {

        CreateUserRequest request = (CreateUserRequest) target;

        if (request.getDepartmentId() != null
                && request.getDepartmentId() <= 0) {
            errors.rejectValue(
                    "departmentId",
                    "departmentId.invalid",
                    "Department ID must be a positive number."
            );
        }

        if (request.getRoleName() != null
                && request.getRoleName().isBlank()) {
            errors.rejectValue(
                    "roleName",
                    "roleName.invalid",
                    "Role name cannot be empty."
            );
        }
    }
}