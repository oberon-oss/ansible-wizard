package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.PassayPasswordValidator;
import eu.oberon.oss.app.aw.auth.config.AuthSecurityConfiguration;
import eu.oberon.oss.app.aw.auth.config.ConfiguredArgon2PasswordEncoder;
import eu.oberon.oss.app.aw.auth.model.AuthRole;
import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.model.AuthUserProfile;
import eu.oberon.oss.app.aw.auth.repository.AuthUserProfileRepository;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import eu.oberon.oss.app.aw.auth.service.AuthenticationService;
import eu.oberon.oss.app.aw.auth.service.PasswordValidatorSettingsValidator;
import eu.oberon.oss.app.aw.auth.service.SettingsService;
import eu.oberon.oss.app.aw.auth.service.UserAccountService;
import eu.oberon.oss.app.aw.errorhandling.ErrorHandlingAutoConfiguration;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitConfig(AuthSecurityIntegrationTest.TestConfiguration.class)
@WebAppConfiguration
class AuthSecurityIntegrationTest {

    private static final String PASSWORD = "correct-password";
    private static final String PASSWORD_HASH = new ConfiguredArgon2PasswordEncoder(
            AuthSecurityIntegrationTest::argon2Settings).encode(PASSWORD);
    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private AuthUserRepository authUserRepository;
    @Autowired
    private AuthUserProfileRepository authUserProfileRepository;
    @Autowired
    private SettingsRepository settingsRepository;
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void authProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.private-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPrivate().getEncoded()));
        registry.add("auth.jwt.public-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded()));
        registry.add("auth.jwt.issuer", () -> "ansible-wizard-auth");
        registry.add("auth.jwt.audience", () -> "ansible-wizard-api");
        registry.add("auth.jwt.lifetime-seconds", () -> 900);
    }

    @BeforeEach
    void setUp() {
        reset(authUserRepository);
        reset(authUserProfileRepository);
        reset(settingsRepository);
        when(settingsRepository.getArgon2Settings()).thenReturn(argon2Settings());
        when(settingsRepository.getPasswordValidatorSettings()).thenReturn(new SettingsRepository.PasswordValidatorSettings(
                1, 1, 1, 1, 8, 100, "abcdefghijklmnopqrstuvwxyz", "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                "0123456789", "!#$%&*+,-./:;<=>?^_~"));
        when(authUserRepository.findByUsername(anyString())).thenAnswer(invocation -> {
            String username = invocation.getArgument(0);
            return switch (username) {
                case "bootstrap" -> Optional.of(user("bootstrap", false, List.of("user")));
                case "admin" -> Optional.of(user("admin", false, List.of("user-admin")));
                case "forced" -> Optional.of(user("forced", true, List.of("user-admin")));
                case "member" -> Optional.of(user("member", false, List.of("user")));
                default -> Optional.empty();
            };
        });
        when(authUserRepository.findAll()).thenReturn(List.of());
        when(authUserRepository.createUser(anyString(), anyString(), anyBoolean(), anyBoolean(), anyList()))
                .thenReturn(2L);
        when(authUserRepository.findRoleNames()).thenReturn(List.of("user", "user-admin"));
        when(authUserRepository.findAllRoles()).thenReturn(List.of(
                new AuthRole("user", "Standard user", 2),
                new AuthRole("user-admin", "Manages users and authentication settings", 1)));
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void allowsDatabaseUserLoginAndDoesNotCreateSession() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .header("username", "bootstrap")
                        .header("password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.passwordChangeRequired").value(false))
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
    }

    @Test
    void rejectsLoginWithJsonCredentialsWithoutHeaders() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.severity").value("WARNING"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(header().exists("X-Correlation-ID"));
    }

    @Test
    void rejectsIncorrectDatabasePassword() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .header("username", "bootstrap")
                        .header("password", "incorrect"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deniesUnknownRoutesAndRequiresAdminRoleForManagement() throws Exception {
        mockMvc.perform(get("/auth/login")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/not-an-auth-endpoint")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/settings/argon")).andExpect(status().isUnauthorized());
        String userToken = login("bootstrap");
        mockMvc.perform(get("/auth/users").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/auth/settings/argon").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        String adminToken = login("admin");
        mockMvc.perform(get("/auth/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/auth/roles").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("user"))
                .andExpect(jsonPath("$[0].description").value("Standard user"))
                .andExpect(jsonPath("$[0].userCount").value(2))
                .andExpect(jsonPath("$[1].userCount").value(1));
    }

    @Test
    void securityFilterErrorsUseTheSharedErrorResponse() throws Exception {
        mockMvc.perform(get("/auth/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.severity").value("WARNING"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(result -> assertEquals(UUID.fromString(result.getResponse().getHeader("X-Correlation-ID")),
                        UUID.fromString(com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(),
                                "$.correlationId"))));

        String userToken = login("bootstrap");
        mockMvc.perform(get("/auth/users").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.severity").value("WARNING"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void usersCanCompleteTheirOwnProfileButForcedPasswordChangeTokensCannot() throws Exception {
        AuthUserProfile profile = new AuthUserProfile("Ada", "Lovelace", "ada@example.org");
        when(authUserProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        String userToken = login("bootstrap");

        mockMvc.perform(get("/auth/profile").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/auth/profile")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Ada","lastName":"Lovelace","email":"ada@example.org"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.lastName").value("Lovelace"))
                .andExpect(jsonPath("$.email").value("ada@example.org"));
        verify(authUserProfileRepository).saveProfile(1L, profile);

        String forcedToken = login("forced");
        mockMvc.perform(get("/auth/profile").header("Authorization", "Bearer " + forcedToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/auth/profile")
                        .header("Authorization", "Bearer " + forcedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Grace","lastName":"Hopper","email":"grace@example.org"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void forcedPasswordChangeTokenCanReadPasswordPolicyAndOnlyChangePassword() throws Exception {
        when(settingsRepository.getPasswordValidationParameters()).thenReturn(passwordValidatorParameters());
        AuthUser[] forcedUser = {user("forced", true, List.of("user-admin"))};
        when(authUserRepository.findByUsername("forced")).thenAnswer(invocation -> Optional.of(forcedUser[0]));
        doAnswer(invocation -> {
            forcedUser[0] = new AuthUser(1, "forced", invocation.getArgument(1), true, false,
                    List.of("user-admin"));
            return null;
        }).when(authUserRepository).updatePassword(eq(1L), anyString(), eq(false));

        String token = mockMvc.perform(post("/auth/login")
                        .header("username", "forced")
                        .header("password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordChangeRequired").value(true))
                .andReturn().getResponse().getContentAsString();
        String accessToken = com.jayway.jsonpath.JsonPath.read(token, "$.accessToken");

        mockMvc.perform(get("/auth/users").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/auth/settings/password-validation-parameters")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimum_password_length").value(12))
                .andExpect(jsonPath("$.maximum_password_length").value(72))
                .andExpect(jsonPath("$.minimum_lowercase_characters").value(2))
                .andExpect(jsonPath("$.minimum_uppercase_characters").value(2))
                .andExpect(jsonPath("$.minimum_numeric_characters").value(2))
                .andExpect(jsonPath("$.minimum_special_characters").value(2));
        mockMvc.perform(put("/auth/password")
                        .header("Authorization", "Bearer " + accessToken)
                        .header("currentPassword", PASSWORD)
                        .header("newPassword", "WAMozart5691"))
                .andExpect(status().isUnprocessableEntity());
        String passwordChangeResponse = mockMvc.perform(put("/auth/password")
                        .header("Authorization", "Bearer " + accessToken)
                        .header("currentPassword", PASSWORD)
                        .header("newPassword", "A-longer-new-password1!"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.passwordChangeRequired").value(false))
                .andReturn().getResponse().getContentAsString();
        String newAccessToken = com.jayway.jsonpath.JsonPath.read(passwordChangeResponse, "$.accessToken");
        mockMvc.perform(get("/auth/users").header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/auth/users").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void createsAndResetsUserPasswordsThroughHeaders() throws Exception {
        String adminToken = login("admin");
        when(authUserRepository.findByUsername("created"))
                .thenReturn(Optional.of(new AuthUser(2, "created", PASSWORD_HASH, true, true, List.of("user"))));

        mockMvc.perform(post("/auth/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("username", "created")
                        .header("password", "Initial-password-123!")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\","
                                + "\"email\":\"ada@example.org\",\"roles\":[\"user\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.lastName").value("Lovelace"))
                .andExpect(jsonPath("$.email").value("ada@example.org"));
        verify(authUserRepository).createUser(eq("created"), anyString(), eq(true), eq(true), eq(List.of("user")));
        verify(authUserProfileRepository).createProfile(2L,
                new AuthUserProfile("Ada", "Lovelace", "ada@example.org"));

        when(authUserRepository.findByUsername("created-disabled"))
                .thenReturn(Optional.of(new AuthUser(3, "created-disabled", PASSWORD_HASH, false, true,
                        List.of("user"))));
        mockMvc.perform(post("/auth/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("username", "created-disabled")
                        .header("password", "Initial-password-123!")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\","
                                + "\"email\":\"ada@example.org\",\"enabled\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.enabled").value(false));
        verify(authUserRepository).createUser(eq("created-disabled"), anyString(), eq(false), eq(true),
                eq(List.of("user")));

        mockMvc.perform(put("/auth/users/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("password", "Reset-password-123!")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
        verify(authUserRepository).updatePassword(eq(1L), anyString(), eq(true));
    }

    @Test
    void getsAndSavesPasswordValidatorSettingsForAdministrators() throws Exception {
        String adminToken = login("admin");
        PasswordValidatorParametersDto storedParameters = passwordValidatorParameters();
        when(settingsRepository.getPasswordValidationParameters()).thenReturn(storedParameters);

        mockMvc.perform(get("/auth/settings/password-validation-parameters")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimum_password_length").value(12))
                .andExpect(jsonPath("$.maximum_password_length").value(72))
                .andExpect(jsonPath("$.lower_case_characters").value("abcdefghijklmno"))
                .andExpect(jsonPath("$.upper_case_characters").value("ABCDEFGHIJKLMNO"))
                .andExpect(jsonPath("$.digits_characters").value("0123456789"))
                .andExpect(jsonPath("$.symbols_characters").value("!@#$%^&*()"));

        mockMvc.perform(put("/auth/settings/password-validation-parameters")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "minimum_password_length": 12,
                                  "maximum_password_length": 72,
                                  "minimum_lowercase_characters": 2,
                                  "minimum_uppercase_characters": 2,
                                  "minimum_numeric_characters": 2,
                                  "minimum_special_characters": 2,
                                  "lower_case_characters": "abcdefghijklmno",
                                  "upper_case_characters": "ABCDEFGHIJKLMNO",
                                  "digits_characters": "0123456789",
                                  "symbols_characters": "!@#$%^&*()"
                                }
                                """))
                .andExpect(status().isNoContent());

        ArgumentCaptor<PasswordValidatorParametersDto> parametersCaptor =
                ArgumentCaptor.forClass(PasswordValidatorParametersDto.class);
        verify(settingsRepository).savePasswordValidationParameters(parametersCaptor.capture(), eq("admin"));
        assertEquals(storedParameters, parametersCaptor.getValue());
    }

    @Test
    void rejectsPasswordValidatorSettingsWithCharactersOutsideTheirUnicodeCategory() throws Exception {
        String adminToken = login("admin");

        mockMvc.perform(put("/auth/settings/password-validation-parameters")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "minimum_password_length": 12,
                                  "maximum_password_length": 72,
                                  "minimum_lowercase_characters": 2,
                                  "minimum_uppercase_characters": 2,
                                  "minimum_numeric_characters": 2,
                                  "minimum_special_characters": 2,
                                  "lower_case_characters": "abcdefghijklmno",
                                  "upper_case_characters": "abc",
                                  "digits_characters": "0123456789",
                                  "symbols_characters": "!@#$%^&*()"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verify(settingsRepository, never()).savePasswordValidationParameters(any(), eq("admin"));
    }

    @Configuration
    @EnableWebMvc
    @Import({AuthSecurityConfiguration.class, AuthController.class, UserManagementController.class,
            PasswordController.class, UserProfileController.class, SettingsController.class, AuthenticationService.class,
            SettingsService.class, PasswordValidatorSettingsValidator.class, PassayPasswordValidator.class,
            UserAccountService.class, ErrorHandlingAutoConfiguration.class})
    static class TestConfiguration {

        @Bean
        AuthUserRepository authUserRepository() {
            return mock(AuthUserRepository.class);
        }

        @Bean
        AuthUserProfileRepository authUserProfileRepository() {
            return mock(AuthUserProfileRepository.class);
        }

        @Bean
        SettingsRepository settingsRepository() {
            return mock(SettingsRepository.class);
        }
    }

    private static PasswordValidatorParametersDto passwordValidatorParameters() {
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

    private String login(String username) throws Exception {
        String response = mockMvc.perform(post("/auth/login")
                        .header("username", username)
                        .header("password", PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(response, "$.accessToken");
    }

    private static AuthUser user(String username, boolean mustChangePassword, List<String> roles) {
        return new AuthUser(1, username, PASSWORD_HASH, true, mustChangePassword, roles);
    }

    private static Argon2SettingsDto argon2Settings() {
        return new Argon2SettingsDto()
                .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2ID)
                .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_3)
                .argon2Iterations(1)
                .argon2MemoryLimit(1024)
                .argon2Parallelism(1)
                .argon2SaltLength(8)
                .argon2HashLength(16)
                .argon2CharacterSet("UTF-8");
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (java.security.GeneralSecurityException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}