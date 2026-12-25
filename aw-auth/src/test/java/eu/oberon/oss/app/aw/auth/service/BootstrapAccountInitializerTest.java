package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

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
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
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
                repository, new BCryptPasswordEncoder(), BOOTSTRAP_PASSWORD);

        //noinspection DataFlowIssue
        initializer.run(null);

        verify(repository, never()).createUser(eq("aw-admin"), anyString(), eq(true), eq(true),
                eq(List.of("user-admin")));
    }
}