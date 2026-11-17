package com.nucleusteq.isms.validation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordPolicyTest {

    @Test
    void acceptsPasswordMeetingPolicy() {
        assertTrue(PasswordPolicy.isValid("Valid-Password-123"));
    }

    @Test
    void rejectsPasswordMissingLengthUppercaseSpecialOrWhitespaceRules() {
        assertFalse(PasswordPolicy.isValid("Short-A1!"));
        assertFalse(PasswordPolicy.isValid("valid-password-123"));
        assertFalse(PasswordPolicy.isValid("ValidPassword12345"));
        assertFalse(PasswordPolicy.isValid("Valid Password-123"));
    }

    @Test
    void enforcesBcryptUtf8ByteLimit() {
        assertTrue(PasswordPolicy.isValid("A!" + "é".repeat(35)));
        assertFalse(PasswordPolicy.isValid("A!" + "é".repeat(36)));
    }
}
