package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class SettingsServiceTest {

    private final SettingsRepository repository = mock(SettingsRepository.class);
    private final SettingsService service = new SettingsService(repository, new PasswordValidatorSettingsValidator());

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("settings-admin", "", List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void retrievesSettingsFromRepository() {
        Argon2SettingsDto argon2Settings = new Argon2SettingsDto().argon2CharacterSet("UTF-8");
        PasswordValidatorParametersDto passwordParameters = validPasswordParameters();
        when(repository.getArgon2Settings()).thenReturn(argon2Settings);
        when(repository.getPasswordValidationParameters()).thenReturn(passwordParameters);

        assertEquals(argon2Settings, service.getArgon2Settings().getBody());
        assertEquals(passwordParameters, service.getPasswordValidationParameters().getBody());
    }

    @Test
    void persistsSettingsWithAuthenticatedUsernameAndReturnsNoContent() {
        Argon2SettingsDto argon2Settings = new Argon2SettingsDto().argon2CharacterSet("UTF-16LE");
        PasswordValidatorParametersDto passwordParameters = validPasswordParameters();

        assertEquals(HttpStatus.NO_CONTENT, service.updateArgon2Settings(argon2Settings).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, service.savePasswordValidationParameters(passwordParameters).getStatusCode());

        verify(repository).updateArgon2Settings(argon2Settings, "settings-admin");
        verify(repository).savePasswordValidationParameters(passwordParameters, "settings-admin");
    }

    @Test
    void rejectsCharacterSetsThatDoNotMatchTheirUnicodeCategory() {
        PasswordValidatorParametersDto invalidParameters = validPasswordParameters()
                .upperCaseCharacters("abc");

        org.springframework.web.server.ResponseStatusException exception = assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.savePasswordValidationParameters(invalidParameters));

        assertEquals(400, exception.getStatusCode().value());
        verify(repository, never()).savePasswordValidationParameters(invalidParameters, "settings-admin");
    }

    private static PasswordValidatorParametersDto validPasswordParameters() {
        return new PasswordValidatorParametersDto()
                .minimumPasswordLength(12)
                .maximumPasswordLength(72)
                .minimumLowercaseCharacters(2)
                .minimumUppercaseCharacters(2)
                .minimumNumericCharacters(2)
                .minimumSpecialCharacters(2)
                .lowerCaseCharacters("abcdefghijklmno")
                .upperCaseCharacters("ABCDEFGHIJKLMNO")
                .digitsCharacters("0123456789")
                .symbolsCharacters("!@#$%^&*()");
    }
}