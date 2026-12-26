package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.PassayPasswordValidator;
import eu.oberon.oss.app.aw.auth.config.ConfiguredArgon2PasswordEncoder;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class UserAccountServiceTest {

    private final AuthUserRepository repository = mock(AuthUserRepository.class);
    private final PasswordEncoder passwordEncoder = new ConfiguredArgon2PasswordEncoder(
            () -> new Argon2SettingsDto()
                    .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2ID)
                    .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_3)
                    .argon2Iterations(1)
                    .argon2MemoryLimit(1024)
                    .argon2Parallelism(1)
                    .argon2SaltLength(8)
                    .argon2HashLength(16)
                    .argon2CharacterSet("UTF-8"));
    private final SettingsRepository settingsRepository = mock(SettingsRepository.class);
    private final PassayPasswordValidator passwordValidator = new PassayPasswordValidator(settingsRepository);
    private final UserAccountService userAccountService = new UserAccountService(repository, passwordEncoder,
            passwordValidator);

    @BeforeEach
    void setUp() {
        when(settingsRepository.getPasswordValidatorSettings()).thenReturn(new SettingsRepository.PasswordValidatorSettings(
                1, 1, 1, 1, 8, 100, "abcdefghijklmnopqrstuvwxyz", "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                "0123456789", "!#$%&*+,-./:;<=>?^_~"));
        when(repository.findByUsername(anyString())).thenAnswer(invocation -> {
            String username = invocation.getArgument(0);
            return switch (username) {
                case "new-user" -> Optional.of(new AuthUser(2, username, passwordEncoder.encode("Temporary-password1!"),
                        true, true, List.of("user")));
                case "aw-admin" -> Optional.of(new AuthUser(1, username, passwordEncoder.encode("admin-password"),
                        true, false, List.of("user-admin")));
                default -> Optional.empty();
            };
        });
    }

    @Test
    void createsUsersWithDefaultRoleAndForcedInitialPasswordChange() {
        UserAccountService.UserResponse response = userAccountService.createUser(
                "new-user", "Temporary-password1!", null);

        assertEquals("new-user", response.username());
        assertEquals(List.of("user"), response.roles());
        assertTrue(response.mustChangePassword());
        verify(repository).createUser(eq("new-user"), anyString(), eq(true), eq(true), eq(List.of("user")));
    }

    @Test
    void passwordChangeRequiresCurrentPasswordAndClearsForcedChangeFlag() {
        String oldHash = passwordEncoder.encode("Old-password-value1!");
        when(repository.findByUsername("aw-admin")).thenReturn(Optional.of(
                new AuthUser(1, "aw-admin", oldHash, true, true, List.of("user-admin"))));

        userAccountService.changePassword("aw-admin", "Old-password-value1!", "New-password-value1!");

        org.mockito.ArgumentCaptor<String> passwordHash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository).updatePassword(eq(1L), passwordHash.capture(), eq(false));
        assertTrue(passwordEncoder.matches("New-password-value1!", passwordHash.getValue()));
    }

    @Test
    void rejectsIncorrectCurrentPasswordAndUnsupportedRoles() {
        String oldHash = passwordEncoder.encode("Old-password-value1!");
        when(repository.findByUsername("aw-admin")).thenReturn(Optional.of(
                new AuthUser(1, "aw-admin", oldHash, true, false, List.of("user-admin"))));

        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> userAccountService.changePassword("aw-admin", "wrong-password", "New-password-value1!"));
        List<String> operator = List.of("operator");
        assertNotNull(operator);
        ResponseStatusException invalidRole = assertThrows(ResponseStatusException.class,
                () -> userAccountService.createUser("new-user", "Temporary-password1!", operator));
        assertEquals(400, invalidRole.getStatusCode().value());
    }

    @Test
    void preventsDisablingTheLastEnabledAdministrator() {
        when(repository.countEnabledUsersWithRole("user-admin")).thenReturn(1);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> userAccountService.disableUser("aw-admin"));

        assertEquals(409, exception.getStatusCode().value());
        verify(repository, never()).updateEnabled(1, false);
    }
}