package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.PassayPasswordValidator;
import eu.oberon.oss.app.aw.auth.config.ConfiguredArgon2PasswordEncoder;
import eu.oberon.oss.app.aw.auth.model.AuthRole;
import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.model.AuthUserProfile;
import eu.oberon.oss.app.aw.auth.repository.AuthUserProfileRepository;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.any;

class UserAccountServiceTest {

    private final AuthUserRepository repository = mock(AuthUserRepository.class);
    private final AuthUserProfileRepository profileRepository = mock(AuthUserProfileRepository.class);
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
    private final UserAccountService userAccountService = new UserAccountService(repository, profileRepository,
            passwordEncoder, passwordValidator);

    @BeforeEach
    void setUp() {
        when(settingsRepository.getPasswordValidatorSettings()).thenReturn(new SettingsRepository.PasswordValidatorSettings(
                1, 1, 1, 1, 8, 100, "abcdefghijklmnopqrstuvwxyz", "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                "0123456789", "!#$%&*+,-./:;<=>?^_~"));
        when(repository.findRoleNames()).thenReturn(List.of("user", "user-admin"));
        when(repository.createUser(anyString(), anyString(), anyBoolean(), eq(true), anyList())).thenReturn(2L);
        when(repository.findByUsername("new-user")).thenReturn(Optional.of(new AuthUser(2, "new-user",
                passwordEncoder.encode("Temporary-password1!"), true, true, List.of("user"))));
        when(repository.findByUsername("aw-admin")).thenReturn(Optional.of(new AuthUser(1, "aw-admin",
                passwordEncoder.encode("admin-password"), true, false, List.of("user-admin"))));
    }

    @Test
    void createsUsersWithDefaultRoleAndForcedInitialPasswordChange() {
        UserAccountService.UserResponse response = userAccountService.createUser(
                "new-user", "Temporary-password1!", "Ada", "Lovelace", "ada@example.org", null);

        assertEquals("new-user", response.username());
        assertEquals(List.of("user"), response.roles());
        assertTrue(response.mustChangePassword());
        assertEquals("Ada", response.firstName());
        assertEquals("Lovelace", response.lastName());
        assertEquals("ada@example.org", response.email());
        verify(repository).createUser(eq("new-user"), anyString(), eq(true), eq(true), eq(List.of("user")));
        verify(profileRepository).createProfile(2L, new AuthUserProfile("Ada", "Lovelace", "ada@example.org"));
    }

    @Test
    void createsUsersDisabledWhenRequested() {
        userAccountService.createUser("new-user", "Temporary-password1!", "Ada", "Lovelace",
                "ada@example.org", false, null);

        verify(repository).createUser(eq("new-user"), anyString(), eq(false), eq(true), eq(List.of("user")));
    }

    @Test
    void updatesUserProfileDetails() {
        AuthUserProfile profile = new AuthUserProfile("Augusta", "King", "augusta@example.org");

        UserAccountService.UserResponse response = userAccountService.updateUser(
                "new-user", null, null, null, profile.firstName(), profile.lastName(), profile.email());

        assertEquals(profile.firstName(), response.firstName());
        assertEquals(profile.lastName(), response.lastName());
        assertEquals(profile.email(), response.email());
        verify(profileRepository).saveProfile(2L, profile);
    }

    @Test
    void preventsRevokingTheDefaultUserRole() {
        List<String> roles = List.of("user-admin");
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> userAccountService.updateUser("new-user", roles, null, null));

        assertEquals(400, exception.getStatusCode().value());
        verify(repository, never()).replaceRoles(anyLong(), anyList());
    }

    @Test
    void requiresNonblankNamesAndAValidEmailBeforeCreatingAnAccount() {
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> userAccountService.createUser("new-user", "Temporary-password1!", " ", "Lovelace",
                        "ada@example.org", null)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> userAccountService.createUser("new-user", "Temporary-password1!", "Ada", "Lovelace",
                        "not-an-email", null)).getStatusCode().value());

        verify(repository, never()).createUser(anyString(), anyString(), eq(true), eq(true), anyList());
        verify(profileRepository, never()).createProfile(eq(2L), any());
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
        ResponseStatusException invalidRole = assertThrows(ResponseStatusException.class,
                () -> userAccountService.createUser("new-user", "Temporary-password1!", "Ada", "Lovelace",
                        "ada@example.org", operator));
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

    @Test
    void deletesRegularUsersAndProtectsBootstrapAndLastAdministratorAccounts() {
        userAccountService.deleteUser("new-user");

        verify(repository).deleteById(2L);
        ResponseStatusException bootstrapException = assertThrows(ResponseStatusException.class,
                () -> userAccountService.deleteUser("aw-admin"));
        assertEquals(400, bootstrapException.getStatusCode().value());
        verify(repository, never()).deleteById(1L);

        when(repository.findByUsername("new-user")).thenReturn(Optional.of(
                new AuthUser(2, "new-user", "hash", true, false, List.of("user-admin"))));
        when(repository.countEnabledUsersWithRole("user-admin")).thenReturn(1);
        ResponseStatusException lastAdminException = assertThrows(ResponseStatusException.class,
                () -> userAccountService.deleteUser("new-user"));
        assertEquals(409, lastAdminException.getStatusCode().value());
        verify(repository, times(1)).deleteById(2L);
    }

    @Test
    void createsAndUpdatesCustomRolesAndAllowsTheirAssignment() {
        AuthRole createdRole = userAccountService.createRole("operator", "Operations team");
        assertEquals(new AuthRole("operator", "Operations team"), createdRole);
        verify(repository).createRole("operator", "Operations team");

        when(repository.findRoleByName("operator")).thenReturn(Optional.of(createdRole));
        when(repository.updateRole("operator", "operator-team", "Updated description")).thenReturn(1);
        AuthRole updatedRole = userAccountService.updateRole("operator", "operator-team", "Updated description");
        assertEquals(new AuthRole("operator-team", "Updated description"), updatedRole);

        when(repository.findRoleNames()).thenReturn(List.of("user", "user-admin", "operator-team"));
        when(repository.createUser(anyString(), anyString(), anyBoolean(), eq(true), anyList())).thenReturn(3L);
        when(repository.findByUsername("role-user")).thenReturn(Optional.of(new AuthUser(3, "role-user", "hash",
                true, true, List.of("operator-team"))));
        UserAccountService.UserResponse newUser = userAccountService.createUser("role-user", "Temporary-password1!",
                "Role", "User", "role-user@example.org", List.of("operator-team"));
        assertEquals(List.of("operator-team"), newUser.roles());
    }

    @Test
    void allowsEditingDefaultRoleDescriptionAndProtectsItsNameAndDeletion() {
        AuthRole defaultRole = new AuthRole("user", "Standard user");
        when(repository.findRoleByName("user")).thenReturn(Optional.of(defaultRole));
        when(repository.updateRole("user", "user", "Updated default role description")).thenReturn(1);
        assertEquals(new AuthRole("user", "Updated default role description"),
                userAccountService.updateRole("user", "user", "Updated default role description"));

        ResponseStatusException updateDefault = assertThrows(ResponseStatusException.class,
                () -> userAccountService.updateRole("user", "member", "Description"));
        assertEquals(400, updateDefault.getStatusCode().value());
        ResponseStatusException deleteDefault = assertThrows(ResponseStatusException.class,
                () -> userAccountService.deleteRole("user"));
        assertEquals(400, deleteDefault.getStatusCode().value());

        AuthRole customRole = new AuthRole("operator", "Operations team");
        when(repository.findRoleByName("operator")).thenReturn(Optional.of(customRole));
        when(repository.deleteRoleIfUnused("operator")).thenReturn(0);
        ResponseStatusException assignedRole = assertThrows(ResponseStatusException.class,
                () -> userAccountService.deleteRole("operator"));
        assertEquals(409, assignedRole.getStatusCode().value());
        verify(repository, never()).deleteRoleIfUnused("user");
    }
}