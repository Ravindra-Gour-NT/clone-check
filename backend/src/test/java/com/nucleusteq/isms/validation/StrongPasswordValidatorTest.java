package com.nucleusteq.isms.validation;

import com.nucleusteq.isms.dto.OrganizationAdminUpdateRequest;
import com.nucleusteq.isms.dto.ResetPasswordRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrongPasswordValidatorTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void resetRequestReportsWeakPasswordOnNewPasswordField() {
        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken("reset-token");
        request.setNewPassword("weak");
        request.setConfirmPassword("weak");

        assertTrue(validator.validate(request).stream()
                .anyMatch(error -> error.getPropertyPath().toString().equals("newPassword")
                        && error.getMessage().equals(PasswordPolicy.MESSAGE)));
    }

    @Test
    void organizationAdminPasswordIsOptionalButValidatedWhenProvided() {
        OrganizationAdminUpdateRequest request = new OrganizationAdminUpdateRequest();
        request.setFirstName("Org");
        request.setLastName("Admin");
        request.setEmail("admin@example.com");

        assertFalse(validator.validate(request).stream()
                .anyMatch(error -> error.getPropertyPath().toString().equals("password")));

        request.setPassword("weak");
        assertTrue(validator.validate(request).stream()
                .anyMatch(error -> error.getPropertyPath().toString().equals("password")
                        && error.getMessage().equals(PasswordPolicy.MESSAGE)));
    }
}
