package eu.oberon.oss.app.aw.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Component
public class AuthApiClient {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String AUTH_ROLES_PATH = "/auth/roles";

    private final RestClient restClient = RestClient.create();
    private final String baseUrl;

    public AuthApiClient(@Value("${aw.gui.auth.base-url}") String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public TokenResponse login(String username, String password) {
        return restClient.post()
                .uri(baseUrl + "/auth/login")
                .header("username", username)
                .header("password", password)
                .retrieve()
                .body(TokenResponse.class);
    }

    public TokenResponse changePassword(String accessToken, String currentPassword, String newPassword) {
        return restClient.put()
                .uri(baseUrl + "/auth/password")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .header("currentPassword", currentPassword)
                .header("newPassword", newPassword)
                .retrieve()
                .body(TokenResponse.class);
    }

    public UserProfile getProfile(String accessToken) {
        return restClient.get()
                .uri(baseUrl + "/auth/profile")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .retrieve()
                .body(UserProfile.class);
    }

    public UserProfile updateProfile(String accessToken, UserProfile profile) {
        return restClient.put()
                .uri(baseUrl + "/auth/profile")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .body(profile)
                .retrieve()
                .body(UserProfile.class);
    }

    public List<AdminUser> listUsers(String accessToken) {
        AdminUser[] users = restClient.get()
                .uri(baseUrl + "/auth/users")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .retrieve()
                .body(AdminUser[].class);
        return users == null ? List.of() : List.of(users);
    }

    public List<AdminRole> listRoles(String accessToken) {
        AdminRole[] roles = restClient.get()
                .uri(baseUrl + AUTH_ROLES_PATH)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .retrieve()
                .body(AdminRole[].class);
        return roles == null ? List.of() : List.of(roles);
    }

    public AdminRole createRole(String accessToken, RoleRequest request) {
        return restClient.post()
                .uri(baseUrl + AUTH_ROLES_PATH)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .body(request)
                .retrieve()
                .body(AdminRole.class);
    }

    public AdminRole updateRole(String accessToken, String roleName, RoleRequest request) {
        return restClient.put()
                .uri(baseUrl + "/auth/roles/{roleName}", roleName)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .body(request)
                .retrieve()
                .body(AdminRole.class);
    }

    public void deleteRole(String accessToken, String roleName) {
        restClient.delete()
                .uri(baseUrl + "/auth/roles/{roleName}", roleName)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .retrieve()
                .toBodilessEntity();
    }

    public AdminUser createUser(String accessToken, String username, String password, CreateUserRequest request) {
        return restClient.post()
                .uri(baseUrl + "/auth/users")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .header("username", username)
                .header("password", password)
                .body(request)
                .retrieve()
                .body(AdminUser.class);
    }

    public AdminUser updateUser(String accessToken, String username, UpdateUserRequest request) {
        return restClient.put()
                .uri(baseUrl + "/auth/users/{username}", username)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .body(request)
                .retrieve()
                .body(AdminUser.class);
    }

    public void deleteUser(String accessToken, String username) {
        restClient.delete()
                .uri(baseUrl + "/auth/users/{username}", username)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .retrieve()
                .toBodilessEntity();
    }

    public PasswordValidatorParameters getPasswordValidatorParameters(String accessToken) {
        return restClient.get()
                .uri(baseUrl + "/auth/settings/password-validation-parameters")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .retrieve()
                .body(PasswordValidatorParameters.class);
    }

    public Argon2Settings getArgon2Settings(String accessToken) {
        return restClient.get()
                .uri(baseUrl + "/auth/settings/argon")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .retrieve()
                .body(Argon2Settings.class);
    }

    public void updateArgon2Settings(String accessToken, Argon2Settings settings) {
        restClient.put()
                .uri(baseUrl + "/auth/settings/argon")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .body(settings)
                .retrieve()
                .toBodilessEntity();
    }

    public void savePasswordValidatorParameters(String accessToken, PasswordValidatorParameters settings) {
        restClient.put()
                .uri(baseUrl + "/auth/settings/password-validation-parameters")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                .body(settings)
                .retrieve()
                .toBodilessEntity();
    }

    public boolean hasUserAdminRole(String accessToken) {
        try {
            restClient.get()
                    .uri(baseUrl + AUTH_ROLES_PATH)
                    .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (RestClientException _) {
            return false;
        }
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, boolean passwordChangeRequired) {
    }

    public record UserProfile(String firstName, String lastName, String email) {
    }

    public record AdminUser(String username, boolean enabled, boolean mustChangePassword, List<String> roles,
                            String firstName, String lastName, String email) {
    }

    public record AdminRole(String name, String description, int userCount) {

        public AdminRole(String name, String description) {
            this(name, description, 0);
        }
    }

    public record RoleRequest(String name, String description) {
    }

    public record CreateUserRequest(String firstName, String lastName, String email, boolean enabled,
                                    List<String> roles) {

        public CreateUserRequest(String firstName, String lastName, String email, boolean enabled) {
            this(firstName, lastName, email, enabled, null);
        }
    }

    public record UpdateUserRequest(String firstName, String lastName, String email, boolean enabled,
                                    List<String> roles) {

        public UpdateUserRequest(String firstName, String lastName, String email, boolean enabled) {
            this(firstName, lastName, email, enabled, null);
        }
    }

    public record Argon2Settings(
            @JsonProperty("argon2_type") String argon2Type,
            @JsonProperty("argon2_version") String argon2Version,
            @JsonProperty("argon2_iterations") int argon2Iterations,
            @JsonProperty("argon2_memory_limit") int argon2MemoryLimit,
            @JsonProperty("argon2_parallelism") int argon2Parallelism,
            @JsonProperty("argon2_salt_length") int argon2SaltLength,
            @JsonProperty("argon2_hash_length") int argon2HashLength,
            @JsonProperty("argon2_character_set") String argon2CharacterSet) {
    }

    public record PasswordValidatorParameters(
            @JsonProperty("minimum_password_length") int minimumPasswordLength,
            @JsonProperty("maximum_password_length") int maximumPasswordLength,
            @JsonProperty("minimum_lowercase_characters") int minimumLowercaseCharacters,
            @JsonProperty("minimum_uppercase_characters") int minimumUppercaseCharacters,
            @JsonProperty("minimum_numeric_characters") int minimumNumericCharacters,
            @JsonProperty("minimum_special_characters") int minimumSpecialCharacters,
            @JsonProperty("lower_case_characters") String lowerCaseCharacters,
            @JsonProperty("upper_case_characters") String upperCaseCharacters,
            @JsonProperty("digits_characters") String digitsCharacters,
            @JsonProperty("symbols_characters") String symbolsCharacters) {
    }
}