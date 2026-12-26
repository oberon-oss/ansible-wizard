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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettingsServiceTest {

    private final SettingsRepository repository = mock(SettingsRepository.class);
    private final SettingsService service = new SettingsService(repository);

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
        PasswordValidatorParametersDto passwordParameters = new PasswordValidatorParametersDto()
                .minimumPasswordLength(12);
        when(repository.getArgon2Settings()).thenReturn(argon2Settings);
        when(repository.getPasswordValidationParameters()).thenReturn(passwordParameters);

        assertEquals(argon2Settings, service.getArgon2Settings().getBody());
        assertEquals(passwordParameters, service.getPasswordValidationParameters().getBody());
    }

    @Test
    void persistsSettingsWithAuthenticatedUsernameAndReturnsNoContent() {
        Argon2SettingsDto argon2Settings = new Argon2SettingsDto().argon2CharacterSet("UTF-16LE");
        PasswordValidatorParametersDto passwordParameters = new PasswordValidatorParametersDto()
                .minimumPasswordLength(12);

        assertEquals(HttpStatus.NO_CONTENT, service.updateArgon2Settings(argon2Settings).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, service.savePasswordValidationParameters(passwordParameters).getStatusCode());

        verify(repository).updateArgon2Settings(argon2Settings, "settings-admin");
        verify(repository).savePasswordValidationParameters(passwordParameters, "settings-admin");
    }
}