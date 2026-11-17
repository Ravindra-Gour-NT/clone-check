package com.nucleusteq.isms.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    private boolean allowBlank;

    @Override
    public void initialize(StrongPassword constraintAnnotation) {
        allowBlank = constraintAnnotation.allowBlank();
    }

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (allowBlank && (password == null || password.isBlank())) {
            return true;
        }
        return PasswordPolicy.isValid(password);
    }
}
