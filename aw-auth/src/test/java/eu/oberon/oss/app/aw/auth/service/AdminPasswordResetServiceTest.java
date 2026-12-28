package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.PassayPasswordValidator;
import eu.oberon.oss.app.aw.auth.config.ConfiguredArgon2PasswordEncoder;
import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AdminPasswordResetServiceTest {

    private final AuthUserRepository authUserRepository = mock(AuthUserRepository.class);
    private final SettingsRepository settingsRepository = mock(SettingsRepository.class);
    private final PassayPasswordValidator passwordValidator = new PassayPasswordValidator(settingsRepository);
    private final PasswordEncoder passwordEncoder = new ConfiguredArgon2PasswordEncoder(() -> new Argon2SettingsDto()
            .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2ID)
            .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_3)
            .argon2Iterations(1)
            .argon2MemoryLimit(1024)
            .argon2Parallelism(1)
            .argon2SaltLength(8)
            .argon2HashLength(16)
            .argon2CharacterSet("UTF-8"));
    private final AdminPasswordResetService service = new AdminPasswordResetService(
            authUserRepository, settingsRepository, passwordValidator, passwordEncoder);

    @Test
    void generatesPolicyCompliantPasswordAndRequiresChangeAtNextLogin() {
        when(authUserRepository.findByUsername("aw-admin")).thenReturn(Optional.of(
                new AuthUser(7, "aw-admin", "old-hash", true, false, List.of("user-admin"))));
        when(settingsRepository.getPasswordValidatorSettings()).thenReturn(passwordSettings());

        String password = service.resetPassword();

        assertEquals(32, password.codePointCount(0, password.length()));
        passwordValidator.validate(password);
        org.mockito.ArgumentCaptor<String> passwordHash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(authUserRepository).updatePassword(eq(7L), passwordHash.capture(), eq(true));
        assertTrue(passwordEncoder.matches(password, passwordHash.getValue()));
    }

    @Test
    void doesNotChangeAnythingWhenAdminAccountDoesNotExist() {
        when(authUserRepository.findByUsername("aw-admin")).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, service::resetPassword);

        verify(settingsRepository, never()).getPasswordValidatorSettings();
        verify(authUserRepository, never()).updatePassword(eq(7L), anyString(), eq(true));
    }

    private static SettingsRepository.PasswordValidatorSettings passwordSettings() {
        return new SettingsRepository.PasswordValidatorSettings(1, 1, 1, 1, 12, 64,
                "abcdefghijklmnopqrstuvwxyz", "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "0123456789", "!#$%&*+,-./:;<=>?^_~");
    }
}