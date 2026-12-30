package eu.oberon.oss.app.aw.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import io.swagger.v3.core.util.Yaml;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.InputStream;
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

    @Test
    void sourceSpecificationUsesTheCommonErrorSchemaForEveryErrorStatus() throws Exception {
        JsonNode specification;
        JsonNode commonSchema;
        try (InputStream input = new ClassPathResource("static/auth/openapi/aw-auth.yaml").getInputStream()) {
            specification = Yaml.mapper().readTree(input);
        }
        try (InputStream input = new ClassPathResource("openapi/schemas/error-response.yaml").getInputStream()) {
            commonSchema = Yaml.mapper().readTree(input);
        }

        assertEquals(commonSchema, specification.path("components").path("schemas").path("ErrorResponse"));
        specification.path("paths").elements().forEachRemaining(pathItem -> pathItem.elements()
                .forEachRemaining(operation -> operation.path("responses").fields().forEachRemaining(responseEntry -> {
                    int statusCode = Integer.parseInt(responseEntry.getKey());
                    if (statusCode < 400) {
                        return;
                    }
                    JsonNode response = responseEntry.getValue();
                    if (response.has("$ref")) {
                        String responseName = response.path("$ref").asText()
                                .substring("#/components/responses/".length());
                        response = specification.path("components").path("responses").path(responseName);
                    }
                    assertEquals("#/components/schemas/ErrorResponse",
                            response.path("content").path("application/json").path("schema").path("$ref").asText(),
                            "Error response " + responseEntry.getKey() + " must use the shared schema");
                })));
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