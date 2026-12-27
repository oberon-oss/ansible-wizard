package eu.oberon.oss.app.aw.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AuthApiClient {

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
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header("currentPassword", currentPassword)
                .header("newPassword", newPassword)
                .retrieve()
                .body(TokenResponse.class);
    }

    public PasswordValidatorParameters getPasswordValidatorParameters(String accessToken) {
        return restClient.get()
                .uri(baseUrl + "/auth/settings/password-validation-parameters")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(PasswordValidatorParameters.class);
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, boolean passwordChangeRequired) {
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