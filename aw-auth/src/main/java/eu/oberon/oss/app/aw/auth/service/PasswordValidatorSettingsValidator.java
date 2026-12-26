package eu.oberon.oss.app.aw.auth.service;

import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.function.IntPredicate;

@Component
public class PasswordValidatorSettingsValidator {

    public void validate(PasswordValidatorParametersDto settings) {
        if (settings == null) {
            throw invalid("Password validator settings are required");
        }

        int minimumPasswordLength = requireMinimum(settings.getMinimumPasswordLength(), 8,
                "minimum_password_length");
        int maximumPasswordLength = requireMinimum(settings.getMaximumPasswordLength(), 15,
                "maximum_password_length");
        int minimumLowercaseCharacters = requireMinimum(settings.getMinimumLowercaseCharacters(), 1,
                "minimum_lowercase_characters");
        int minimumUppercaseCharacters = requireMinimum(settings.getMinimumUppercaseCharacters(), 1,
                "minimum_uppercase_characters");
        int minimumNumericCharacters = requireMinimum(settings.getMinimumNumericCharacters(), 1,
                "minimum_numeric_characters");
        int minimumSpecialCharacters = requireMinimum(settings.getMinimumSpecialCharacters(), 1,
                "minimum_special_characters");

        if (maximumPasswordLength < minimumPasswordLength) {
            throw invalid("maximum_password_length must be greater than or equal to minimum_password_length");
        }
        long minimumRequiredCharacters = (long) minimumLowercaseCharacters + minimumUppercaseCharacters
                + minimumNumericCharacters + minimumSpecialCharacters;
        if (minimumRequiredCharacters > maximumPasswordLength) {
            throw invalid("The minimum required character counts exceed maximum_password_length");
        }

        validateCharacterSet(settings.getLowerCaseCharacters(), "lower_case_characters",
                Character::isLowerCase, "Unicode lowercase letters");
        validateCharacterSet(settings.getUpperCaseCharacters(), "upper_case_characters",
                Character::isUpperCase, "Unicode uppercase letters");
        validateCharacterSet(settings.getDigitsCharacters(), "digits_characters",
                Character::isDigit, "Unicode decimal digits");
        validateCharacterSet(settings.getSymbolsCharacters(), "symbols_characters",
                PasswordValidatorSettingsValidator::isPunctuationOrSymbol,
                "Unicode punctuation or symbols (excluding whitespace)");
    }

    private static int requireMinimum(Integer value, int minimum, String field) {
        if (value == null || value < minimum) {
            throw invalid(field + " must be at least " + minimum);
        }
        return value;
    }

    private static void validateCharacterSet(String characters, String field, IntPredicate category,
                                             String expectedCategory) {
        if (characters == null || characters.isEmpty()
                || characters.codePoints().anyMatch(category.negate())) {
            throw invalid(field + " must contain only " + expectedCategory);
        }
    }

    private static boolean isPunctuationOrSymbol(int codePoint) {
        return switch (Character.getType(codePoint)) {
            case Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION,
                    Character.START_PUNCTUATION, Character.END_PUNCTUATION,
                    Character.OTHER_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION,
                    Character.FINAL_QUOTE_PUNCTUATION, Character.MATH_SYMBOL,
                    Character.CURRENCY_SYMBOL, Character.MODIFIER_SYMBOL,
                    Character.OTHER_SYMBOL -> true;
            default -> false;
        };
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}