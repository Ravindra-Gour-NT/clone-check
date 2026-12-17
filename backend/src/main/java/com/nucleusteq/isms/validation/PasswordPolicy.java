package com.nucleusteq.isms.validation;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    public static final String MESSAGE =
            "Password must be at least 14 characters, include an uppercase letter "
                    + "and a special character, contain no spaces, and be no more "
                    + "than 72 UTF-8 bytes";

    private PasswordPolicy() {
    }

    public static boolean isValid(String password) {
        if (password == null
                || password.codePointCount(0, password.length()) < 14
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return false;
        }

        boolean hasUppercase = false;
        boolean hasSpecialCharacter = false;

        for (int offset = 0; offset < password.length();) {
            int codePoint = password.codePointAt(offset);
            offset += Character.charCount(codePoint);

            if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
                return false;
            }

            hasUppercase |= Character.isUpperCase(codePoint);
            hasSpecialCharacter |= isPunctuationOrSymbol(codePoint);
        }

        return hasUppercase && hasSpecialCharacter;
    }

    private static boolean isPunctuationOrSymbol(int codePoint) {
        int type = Character.getType(codePoint);
        return switch (type) {
            case Character.DASH_PUNCTUATION,
                    Character.START_PUNCTUATION,
                    Character.END_PUNCTUATION,
                    Character.CONNECTOR_PUNCTUATION,
                    Character.OTHER_PUNCTUATION,
                    Character.MATH_SYMBOL,
                    Character.CURRENCY_SYMBOL,
                    Character.MODIFIER_SYMBOL,
                    Character.OTHER_SYMBOL,
                    Character.INITIAL_QUOTE_PUNCTUATION,
                    Character.FINAL_QUOTE_PUNCTUATION -> true;
            default -> false;
        };
    }
}
