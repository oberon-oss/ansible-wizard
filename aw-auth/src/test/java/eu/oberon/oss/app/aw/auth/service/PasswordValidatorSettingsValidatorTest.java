package eu.oberon.oss.app.aw.auth.service;

import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PasswordValidatorSettingsValidatorTest {

    private final PasswordValidatorSettingsValidator validator = new PasswordValidatorSettingsValidator();

    @Test
    void acceptsUnicodeLettersDigitsAndSupplementarySymbols() {
        assertDoesNotThrow(() -> validator.validate(validSettings()));
    }

    @Test
    void rejectsCharactersOutsideTheirUnicodeCategories() {
        PasswordValidatorParametersDto settings = validSettings().upperCaseCharacters("abc");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> validator.validate(settings));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void rejectsWhitespaceInTheSymbolSet() {
        PasswordValidatorParametersDto settings = validSettings().symbolsCharacters("★ ");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> validator.validate(settings));

        assertEquals(400, exception.getStatusCode().value());
    }

    private static PasswordValidatorParametersDto validSettings() {
        return new PasswordValidatorParametersDto()
                .minimumPasswordLength(8)
                .maximumPasswordLength(20)
                .minimumLowercaseCharacters(1)
                .minimumUppercaseCharacters(1)
                .minimumNumericCharacters(1)
                .minimumSpecialCharacters(1)
                .lowerCaseCharacters("αβ")
                .upperCaseCharacters("ΑΒ")
                .digitsCharacters("٠١")
                .symbolsCharacters("★𝄞");
    }
}