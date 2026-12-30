package eu.oberon.oss.app.rest.backend.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import eu.oberon.oss.app.aw.errorhandling.ErrorHandlingAutoConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitConfig(SecurityConfigurationTest.TestConfiguration.class)
@WebAppConfiguration
class SecurityConfigurationTest {

    private static final String ISSUER = "ansible-wizard-auth";
    private static final String AUDIENCE = "ansible-wizard-api";
    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Autowired
    private WebApplicationContext context;
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.public-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded()));
        registry.add("auth.jwt.issuer", () -> ISSUER);
        registry.add("auth.jwt.audience", () -> AUDIENCE);
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void rejectsUnauthenticatedRequests() throws Exception {
        mockMvc.perform(post("/secured"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.severity").value("WARNING"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(header().exists("X-Correlation-ID"));
    }

    @Test
    void allowsSwaggerAndApiDocsWithoutAuthentication() throws Exception {
        for (String path : new String[]{"/swagger-ui.html", "/swagger-ui/index.html",
                "/v3/api-docs", "/v3/api-docs/swagger-config", "/v3/api-docs.yaml"}) {
            mockMvc.perform(get(path)).andExpect(status().isOk());
            mockMvc.perform(get("/ansible-wizard" + path).servletPath("/ansible-wizard").pathInfo(path))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void keepsSimilarPathsAndNonGetRequestsProtected() throws Exception {
        mockMvc.perform(get("/swagger-ui-private")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v3/api-docs-private")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/ansible-wizard/swagger-ui-private")
                        .servletPath("/ansible-wizard").pathInfo("/swagger-ui-private"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    @Test
    void allowsAuthenticatedRequestsWithoutCsrfOrCreatingASession() throws Exception {
        mockMvc.perform(post("/secured").header("Authorization", "Bearer " + token(KEY_PAIR, ISSUER, AUDIENCE,
                        "test-user", Instant.now().plusSeconds(120))))
                .andExpect(status().isOk())
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
    }

    @Test
    void rejectsExpiredTokens() throws Exception {
        mockMvc.perform(get("/secured").header("Authorization", "Bearer " + token(KEY_PAIR, ISSUER, AUDIENCE,
                        "test-user", Instant.now().minusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokensRequiringPasswordChangeFromBackendEndpoints() throws Exception {
        mockMvc.perform(get("/secured").header("Authorization", "Bearer " + token(KEY_PAIR, ISSUER, AUDIENCE,
                        "test-user", Instant.now().plusSeconds(120), true)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.severity").value("WARNING"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void rejectsTokensWithoutAnApplicationRole() throws Exception {
        mockMvc.perform(get("/secured").header("Authorization", "Bearer " + token(KEY_PAIR, ISSUER, AUDIENCE,
                        "test-user", Instant.now().plusSeconds(120), List.of(), false)))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsTokensWithWrongIssuerOrAudience() throws Exception {
        mockMvc.perform(get("/secured").header("Authorization", "Bearer " + token(KEY_PAIR, "wrong-issuer",
                        AUDIENCE, "test-user", Instant.now().plusSeconds(120))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/secured").header("Authorization", "Bearer " + token(KEY_PAIR, ISSUER,
                        "wrong-audience", "test-user", Instant.now().plusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokensWithWrongSignatureMalformedValueOrMissingSubject() throws Exception {
        mockMvc.perform(get("/secured").header("Authorization", "Bearer " + token(generateKeyPair(), ISSUER,
                        AUDIENCE, "test-user", Instant.now().plusSeconds(120))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/secured").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/secured").header("Authorization", "Bearer " + token(KEY_PAIR, ISSUER, AUDIENCE,
                        "", Instant.now().plusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfiguration.class, ErrorHandlingAutoConfiguration.class})
    static class TestConfiguration {

        @Bean
        TestController testController() {
            return new TestController();
        }
    }

    @RestController
    static class TestController {

        @GetMapping({"/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs",
                "/v3/api-docs/swagger-config", "/v3/api-docs.yaml"})
        String documentation() {
            return "ok";
        }

        @PostMapping("/secured")
        String secured() {
            return "ok";
        }
    }

    private static String token(KeyPair keyPair, String issuer, String audience, String subject, Instant expiresAt) {
        return token(keyPair, issuer, audience, subject, expiresAt, List.of("ROLE_user"), false);
    }

    @SuppressWarnings("SameParameterValue")
    private static String token(KeyPair keyPair, String issuer, String audience, String subject, Instant expiresAt,
                                boolean passwordChangeRequired) {
        return token(keyPair, issuer, audience, subject, expiresAt, List.of("ROLE_user"), passwordChangeRequired);
    }

    private static String token(KeyPair keyPair, String issuer, String audience, String subject, Instant expiresAt,
                                List<String> roles, boolean passwordChangeRequired) {
        var rsaKey = new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .privateKey((RSAPrivateKey) keyPair.getPrivate())
                .build();
        JwtEncoder encoder = new NimbusJwtEncoder(
                new ImmutableJWKSet<>(new JWKSet(rsaKey)));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(subject)
                .issuedAt(expiresAt.isBefore(now) ? expiresAt.minusSeconds(120) : now.minusSeconds(1))
                .expiresAt(expiresAt)
                .claim("roles", roles)
                .claim("password_change_required", passwordChangeRequired)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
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
