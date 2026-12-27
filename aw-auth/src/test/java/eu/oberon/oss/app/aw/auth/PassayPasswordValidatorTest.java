package eu.oberon.oss.app.aw.auth;

import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PassayPasswordValidatorTest {

    private final SettingsRepository settingsRepository = mock(SettingsRepository.class);
    private final PassayPasswordValidator passwordValidator = new PassayPasswordValidator(settingsRepository);

    @Test
    void acceptsUnicodePasswordPolicyAndCountsSupplementaryCodePointsOnce() {
        when(settingsRepository.getPasswordValidatorSettings()).thenReturn(new SettingsRepository.PasswordValidatorSettings(
                1, 1, 1, 1, 4, 4, "α", "Ω", "٢", "𝄞"));

        assertDoesNotThrow(() -> passwordValidator.validate("αΩ٢𝄞"));
    }

    @Test
    void rejectsPasswordThatDoesNotMatchTheConfiguredCharacterSets() {
        when(settingsRepository.getPasswordValidatorSettings()).thenReturn(new SettingsRepository.PasswordValidatorSettings(
                1, 1, 1, 1, 4, 4, "α", "Ω", "٢", "𝄞"));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> passwordValidator.validate("αA٢𝄞"));

        assertEquals(422, exception.getStatusCode().value());
    }
}