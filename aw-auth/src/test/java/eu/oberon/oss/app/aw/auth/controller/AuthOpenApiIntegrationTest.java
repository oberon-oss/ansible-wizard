package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:auth-openapi;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always"
})
class AuthOpenApiIntegrationTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final String PUBLIC_SPEC_URL = "/ansible-wizard/auth/openapi/aw-auth.yaml";

    @LocalServerPort
    private int port;

    @MockitoBean
    private AuthUserRepository authUserRepository;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @DynamicPropertySource
    static void authProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.private-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPrivate().getEncoded()));
        registry.add("auth.jwt.public-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded()));
    }

    @Test
    void publishesSwaggerUiAndTheOpenApi31ContractWithoutAuthentication() throws Exception {
        HttpResponse<String> swaggerUi = get("/auth/swagger-ui.html");
        assertEquals(200, swaggerUi.statusCode());

        HttpResponse<String> specification = get("/auth/openapi/aw-auth.yaml");
        assertEquals(200, specification.statusCode());
        assertTrue(specification.body().startsWith("openapi: 3.1.0"));

        HttpResponse<String> swaggerConfig = get("/auth/v3/api-docs/swagger-config");
        assertEquals(200, swaggerConfig.statusCode());
        assertTrue(swaggerConfig.body().contains(PUBLIC_SPEC_URL));

        assertEquals(401, get("/auth/users").statusCode());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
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