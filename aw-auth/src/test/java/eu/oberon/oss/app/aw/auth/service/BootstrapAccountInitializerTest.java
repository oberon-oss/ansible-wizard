package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.config.ConfiguredArgon2PasswordEncoder;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class BootstrapAccountInitializerTest {

    private static final String BOOTSTRAP_PASSWORD = "aw-admin-replace-password";

    @Test
    void createsDefaultAdminWithEncodedPasswordAndForcedChange() {
        AuthUserRepository repository = mock(AuthUserRepository.class);
        PasswordEncoder passwordEncoder = passwordEncoder();
        when(repository.existsByUsername("aw-admin")).thenReturn(false);
        BootstrapAccountInitializer initializer = new BootstrapAccountInitializer(
                repository, passwordEncoder, BOOTSTRAP_PASSWORD);

        initializer.run(new DefaultApplicationArguments());

        org.mockito.ArgumentCaptor<String> passwordHash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository).createUser(eq("aw-admin"), passwordHash.capture(), eq(true), eq(true),
                eq(List.of("user-admin")));
        assertTrue(passwordEncoder.matches(BOOTSTRAP_PASSWORD, passwordHash.getValue()));
        verify(repository).ensureRole("user", "Standard user");
        verify(repository).ensureRole("user-admin", "Manages users and authentication settings");
    }

    @Test
    void doesNotResetExistingAdminPasswordOnRestart() {
        AuthUserRepository repository = mock(AuthUserRepository.class);
        when(repository.existsByUsername("aw-admin")).thenReturn(true);
        BootstrapAccountInitializer initializer = new BootstrapAccountInitializer(
                repository, passwordEncoder(), BOOTSTRAP_PASSWORD);

        initializer.run(new DefaultApplicationArguments());

        verify(repository, never()).createUser(eq("aw-admin"), anyString(), eq(true), eq(true),
                eq(List.of("user-admin")));
    }

    @Test
    void doesNotInitializeBootstrapAccountDuringPasswordResetCommand() {
        AuthUserRepository repository = mock(AuthUserRepository.class);
        BootstrapAccountInitializer initializer = new BootstrapAccountInitializer(
                repository, passwordEncoder(), BOOTSTRAP_PASSWORD);

        Assertions.assertDoesNotThrow(() -> initializer.run(
                new DefaultApplicationArguments("--" + ResetAdminPasswordCommand.OPTION_NAME)));

        verify(repository, never()).ensureRole(anyString(), anyString());
        verify(repository, never()).existsByUsername("aw-admin");
    }

    private PasswordEncoder passwordEncoder() {
        return new ConfiguredArgon2PasswordEncoder(() -> new Argon2SettingsDto()
                .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2ID)
                .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_3)
                .argon2Iterations(1)
                .argon2MemoryLimit(1024)
                .argon2Parallelism(1)
                .argon2SaltLength(8)
                .argon2HashLength(16)
                .argon2CharacterSet("UTF-8"));
    }
}