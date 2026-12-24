package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.config.AuthSecurityConfiguration;
import eu.oberon.oss.app.aw.auth.service.AuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitConfig(AuthSecurityIntegrationTest.TestConfiguration.class)
@WebAppConfiguration
class AuthSecurityIntegrationTest {

    private static final String PASSWORD = "correct-password";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder().encode(PASSWORD);
    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Autowired
    private WebApplicationContext context;
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void authProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.username", () -> "bootstrap");
        registry.add("auth.password-hash", () -> Objects.requireNonNull(PASSWORD_HASH));
        registry.add("auth.jwt.private-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPrivate().getEncoded()));
        registry.add("auth.jwt.public-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded()));
        registry.add("auth.jwt.issuer", () -> "ansible-wizard-auth");
        registry.add("auth.jwt.audience", () -> "ansible-wizard-api");
        registry.add("auth.jwt.lifetime-seconds", () -> 900);
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void allowsBootstrapLoginAndDoesNotCreateSession() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"bootstrap\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
    }

    @Test
    void rejectsIncorrectBootstrapPassword() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"bootstrap\",\"password\":\"incorrect\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deniesRequestsOtherThanPostLogin() throws Exception {
        mockMvc.perform(get("/auth/login")).andExpect(status().isForbidden());
        mockMvc.perform(get("/not-an-auth-endpoint")).andExpect(status().isForbidden());
    }

    @Configuration
    @EnableWebMvc
    @Import({AuthSecurityConfiguration.class, AuthController.class, AuthenticationService.class,
            AuthenticationExceptionHandler.class})
    static class TestConfiguration {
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