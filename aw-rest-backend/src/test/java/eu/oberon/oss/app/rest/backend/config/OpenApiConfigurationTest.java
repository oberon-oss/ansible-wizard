package eu.oberon.oss.app.rest.backend.config;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.core.util.Yaml;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:openapi;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.mvc.servlet.path=/ansible-wizard"
})
class OpenApiConfigurationTest {

    private static final String BEARER_AUTH = "bearerAuth";
    private static final String COLLECTION_PATH = "/api/v1/ansible-user";
    private static final String ITEM_PATH = "/api/v1/ansible-user/{id}";
    private static final String PUBLIC_PREFIX = "/ansible-wizard";
    private static final KeyPair KEY_PAIR = generateKeyPair();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Value("${local.server.port}")
    private int port;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.jwt.public-key-base64", () -> Base64.getEncoder().encodeToString(KEY_PAIR.getPublic().getEncoded()));
    }

    @Test
    void publishesOpenApiAndSwaggerUnderTheServletPrefix() throws Exception {
        HttpResponse<String> apiDocsResponse = get(PUBLIC_PREFIX + "/v3/api-docs");
        assertEquals(HttpStatus.OK.value(), apiDocsResponse.statusCode());
        JsonNode openApi = Json.mapper().readTree(apiDocsResponse.body());

        assertBearerScheme(openApi);
        JsonNode paths = openApi.path("paths");
        assertEquals(2, paths.size());
        assertEquals(2, operationCount(paths.path(COLLECTION_PATH)));
        assertEquals(3, operationCount(paths.path(ITEM_PATH)));
        JsonNode servers = openApi.path("servers");
        assertFalse(servers.isEmpty());
        assertTrue(servers.get(0).path("url").asText().endsWith(PUBLIC_PREFIX));
        paths.elements().forEachRemaining(pathItem -> pathItem.elements()
                .forEachRemaining(operation -> assertEffectivelySecured(openApi, operation)));
        assertTrue(paths.path(COLLECTION_PATH).path("get").path("responses").has("401"));

        HttpResponse<String> swaggerConfigResponse = get(PUBLIC_PREFIX + "/v3/api-docs/swagger-config");
        assertEquals(HttpStatus.OK.value(), swaggerConfigResponse.statusCode());
        JsonNode swaggerConfig = Json.mapper().readTree(swaggerConfigResponse.body());
        assertEquals(PUBLIC_PREFIX + "/v3/api-docs", swaggerConfig.path("url").asText());
        assertEquals(HttpStatus.OK.value(), get(PUBLIC_PREFIX + "/swagger-ui.html").statusCode());
        assertEquals(HttpStatus.OK.value(), get(PUBLIC_PREFIX + "/swagger-ui/index.html").statusCode());
    }

    @Test
    void protectsBackendOperationsUnderTheServletPrefix() throws Exception {
        assertEquals(HttpStatus.UNAUTHORIZED.value(), get(PUBLIC_PREFIX + COLLECTION_PATH).statusCode());
    }

    @Test
    void sourceSpecificationDeclaresGlobalBearerAuthenticationAndUnauthorizedListResponse() throws Exception {
        try (InputStream specification = new ClassPathResource("openapi/aw-backend.yaml").getInputStream()) {
            JsonNode openApi = Yaml.mapper().readTree(specification);

            assertBearerScheme(openApi);
            JsonNode paths = openApi.path("paths");
            assertTrue(paths.path(COLLECTION_PATH).path("get").path("responses").has("401"));
            assertEquals(2, operationCount(paths.path(COLLECTION_PATH)));
            assertEquals(3, operationCount(paths.path(ITEM_PATH)));
            paths.elements().forEachRemaining(pathItem -> pathItem.elements()
                    .forEachRemaining(operation -> assertEffectivelySecured(openApi, operation)));
            assertErrorResponseContract(openApi);
        }
    }

    private static void assertErrorResponseContract(JsonNode openApi) throws Exception {
        JsonNode commonSchema;
        try (InputStream schema = new ClassPathResource("openapi/schemas/error-response.yaml").getInputStream()) {
            commonSchema = Yaml.mapper().readTree(schema);
        }
        assertEquals(commonSchema, openApi.path("components").path("schemas").path("ErrorResponse"));

        openApi.path("paths").elements().forEachRemaining(pathItem -> pathItem.elements().forEachRemaining(operation -> {
            JsonNode responses = operation.path("responses");
            responses.fields().forEachRemaining(responseEntry -> {
                int statusCode = Integer.parseInt(responseEntry.getKey());
                if (statusCode < 400) {
                    return;
                }
                JsonNode response = responseEntry.getValue();
                if (response.has("$ref")) {
                    String responseName = response.path("$ref").asText().substring("#/components/responses/".length());
                    response = openApi.path("components").path("responses").path(responseName);
                }
                assertEquals("#/components/schemas/ErrorResponse",
                        response.path("content").path("application/json").path("schema").path("$ref").asText(),
                        "Error response " + responseEntry.getKey() + " must use the shared schema");
            });
        }));
    }

    private static void assertBearerScheme(JsonNode openApi) {
        JsonNode scheme = openApi.path("components").path("securitySchemes").path(BEARER_AUTH);
        assertEquals("http", scheme.path("type").asText());
        assertEquals("bearer", scheme.path("scheme").asText());
        assertEquals("JWT", scheme.path("bearerFormat").asText());
    }

    private static void assertEffectivelySecured(JsonNode openApi, JsonNode operation) {
        JsonNode security = operation.has("security") ? operation.path("security") : openApi.path("security");
        boolean usesBearerAuth = false;
        for (JsonNode requirement : security) {
            usesBearerAuth |= requirement.has(BEARER_AUTH);
        }
        assertTrue(usesBearerAuth);
    }

    private static int operationCount(JsonNode pathItem) {
        int operationCount = 0;
        for (String method : List.of("get", "post", "put", "delete", "patch", "head", "options", "trace")) {
            if (pathItem.has(method)) {
                operationCount++;
            }
        }
        return operationCount;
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