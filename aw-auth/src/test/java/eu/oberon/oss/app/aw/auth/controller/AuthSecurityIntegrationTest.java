package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.config.AuthSecurityConfiguration;
import eu.oberon.oss.app.aw.auth.config.ConfiguredArgon2PasswordEncoder;
import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import eu.oberon.oss.app.aw.auth.service.AuthenticationService;
import eu.oberon.oss.app.aw.auth.service.UserAccountService;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
        when(authUserRepository.findRoleNames()).thenReturn(List.of("user", "user-admin"));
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
                .andExpect(status().isBadRequest());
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
                .andExpect(jsonPath("$[0]").value("user"));
    }

    @Test
    void forcedPasswordChangeTokenHasNoRolesAndCanOnlyChangePassword() throws Exception {
        String token = mockMvc.perform(post("/auth/login")
                        .header("username", "forced")
                        .header("password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordChangeRequired").value(true))
                .andReturn().getResponse().getContentAsString();
        String accessToken = com.jayway.jsonpath.JsonPath.read(token, "$.accessToken");

        mockMvc.perform(get("/auth/users").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/auth/password")
                        .header("Authorization", "Bearer " + accessToken)
                        .header("currentPassword", PASSWORD)
                        .header("newPassword", "a-longer-new-password"))
                .andExpect(status().isOk());
    }

    @Test
    void createsAndResetsUserPasswordsThroughHeaders() throws Exception {
        String adminToken = login("admin");
        when(authUserRepository.findByUsername("created"))
                .thenReturn(Optional.of(user("created", true, List.of("user"))));

        mockMvc.perform(post("/auth/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("username", "created")
                        .header("password", "initial-password-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"user\"]}"))
                .andExpect(status().isCreated());
        verify(authUserRepository).createUser(eq("created"), anyString(), eq(true), eq(true), eq(List.of("user")));

        mockMvc.perform(put("/auth/users/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("password", "reset-password-123")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
        verify(authUserRepository).updatePassword(eq(1L), anyString(), eq(true));
    }

    @Configuration
    @EnableWebMvc
    @Import({AuthSecurityConfiguration.class, AuthController.class, UserManagementController.class,
            PasswordController.class, AuthenticationService.class, UserAccountService.class,
            AuthenticationExceptionHandler.class})
    static class TestConfiguration {

        @Bean
        AuthUserRepository authUserRepository() {
            return mock(AuthUserRepository.class);
        }

        @Bean
        SettingsRepository settingsRepository() {
            SettingsRepository settingsRepository = mock(SettingsRepository.class);
            when(settingsRepository.getArgon2Settings()).thenReturn(argon2Settings());
            return settingsRepository;
        }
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