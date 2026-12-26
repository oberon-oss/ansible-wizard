package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import eu.oberon.oss.app.aw.auth.config.ConfiguredArgon2PasswordEncoder;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BootstrapAccountInitializerTest {

    private static final String BOOTSTRAP_PASSWORD = "aw-admin-replace-password";

    @Test
    void createsDefaultAdminWithEncodedPasswordAndForcedChange() {
        AuthUserRepository repository = mock(AuthUserRepository.class);
        PasswordEncoder passwordEncoder = passwordEncoder();
        when(repository.existsByUsername("aw-admin")).thenReturn(false);
        BootstrapAccountInitializer initializer = new BootstrapAccountInitializer(
                repository, passwordEncoder, BOOTSTRAP_PASSWORD);

        //noinspection DataFlowIssue
        initializer.run(null);

        org.mockito.ArgumentCaptor<String> passwordHash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository).createUser(eq("aw-admin"), passwordHash.capture(), eq(true), eq(true),
                eq(List.of("user-admin")));
        assertTrue(passwordEncoder.matches(BOOTSTRAP_PASSWORD, passwordHash.getValue()));
        verify(repository).ensureRole("user");
        verify(repository).ensureRole("user-admin");
    }

    @Test
    void doesNotResetExistingAdminPasswordOnRestart() {
        AuthUserRepository repository = mock(AuthUserRepository.class);
        when(repository.existsByUsername("aw-admin")).thenReturn(true);
        BootstrapAccountInitializer initializer = new BootstrapAccountInitializer(
                repository, passwordEncoder(), BOOTSTRAP_PASSWORD);

        //noinspection DataFlowIssue
        initializer.run(null);

        verify(repository, never()).createUser(eq("aw-admin"), anyString(), eq(true), eq(true),
                eq(List.of("user-admin")));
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