package eu.oberon.oss.app.aw.controller;

import eu.oberon.oss.app.aw.auth.AuthApiClient;
import eu.oberon.oss.app.aw.auth.AuthApiClient.PasswordValidatorParameters;
import eu.oberon.oss.app.aw.auth.AuthApiClient.TokenResponse;
import eu.oberon.oss.app.aw.auth.AuthApiClient.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Pattern;

@Controller
public class LoginController {

    private static final String MODEL_USERNAME = "username";
    private static final String ERROR_ATTRIBUTE = "error";
    private static final String LOGIN_VIEW = "login";
    private static final String LOGIN_REDIRECT = "redirect:/login";
    private static final String HOME_REDIRECT = "redirect:/";
    private static final String PASSWORD_CHANGE_REDIRECT = "redirect:/password-change";
    private static final String PROFILE_REDIRECT = "redirect:/profile";
    private static final String USERNAME = "authenticatedUsername";
    private static final String ACCESS_TOKEN = "accessToken";
    private static final String ACCESS_TOKEN_EXPIRES_AT = "accessTokenExpiresAt";
    private static final String PASSWORD_CHANGE_REQUIRED = "passwordChangeRequired";
    private static final String PROFILE_COMPLETION_REQUIRED = "profileCompletionRequired";
    private static final String CSRF_TOKEN = "csrfToken";
    private static final String HEADER_USERNAME = "headerUsername";
    private static final String AUTH_SERVICE_UNAVAILABLE =
            "Could not reach the authentication service. Please try again.";
    private static final Pattern VALID_USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,64}");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthApiClient authApiClient;
    private final BuildProperties buildProperties;

    public LoginController(AuthApiClient authApiClient, BuildProperties buildProperties) {
        this.authApiClient = authApiClient;
        this.buildProperties = buildProperties;
    }

    @ModelAttribute("applicationVersion")
    public String applicationVersion() {
        return buildProperties.getVersion();
    }

    @GetMapping("/")
    public String home(HttpSession session, Model model) {
        if (!isAuthenticated(session)) {
            return "welcome";
        }
        if (isPasswordChangeRequired(session)) {
            return PASSWORD_CHANGE_REDIRECT;
        }
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        model.addAttribute(MODEL_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(HEADER_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(CSRF_TOKEN, csrfToken(session));
        return "home";
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) Boolean changed, HttpSession session, Model model) {
        if (isAuthenticated(session)) {
            return authenticatedRedirect(isPasswordChangeRequired(session), isProfileCompletionRequired(session));
        }
        if (Boolean.TRUE.equals(changed)) {
            model.addAttribute(ERROR_ATTRIBUTE, "Your password was changed. Please sign in with your new password.");
        }
        model.addAttribute(CSRF_TOKEN, csrfToken(session));
        return LOGIN_VIEW;
    }

    @PostMapping("/login")
    public String login(@RequestParam(required = false) String username,
                        @RequestParam(required = false) String password,
                        @RequestParam(required = false) String csrfToken,
                        HttpServletRequest request,
                        HttpServletResponse response,
                        Model model) {
        HttpSession session = request.getSession(true);
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            model.addAttribute(ERROR_ATTRIBUTE, "Your sign-in form expired. Please try again.");
            model.addAttribute(MODEL_USERNAME, safeUsername(username));
            model.addAttribute(CSRF_TOKEN, csrfToken(session));
            return LOGIN_VIEW;
        }
        if (username == null || !VALID_USERNAME.matcher(username).matches() || password == null || password.isBlank()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute(ERROR_ATTRIBUTE, "Enter a valid username and password.");
            model.addAttribute(MODEL_USERNAME, safeUsername(username));
            model.addAttribute(CSRF_TOKEN, csrfToken(session));
            return LOGIN_VIEW;
        }

        try {
            TokenResponse token = authApiClient.login(username, password);
            if (isValidToken(token)) {
                model.addAttribute(ERROR_ATTRIBUTE, "The authentication service returned an invalid response.");
                model.addAttribute(MODEL_USERNAME, safeUsername(username));
                model.addAttribute(CSRF_TOKEN, csrfToken(session));
                return LOGIN_VIEW;
            }
            boolean profileCompletionRequired = !token.passwordChangeRequired()
                    && requiresProfileCompletion(token.accessToken());
            request.changeSessionId();
            session.setAttribute(USERNAME, username);
            storeToken(session, token);
            session.setAttribute(PASSWORD_CHANGE_REQUIRED, token.passwordChangeRequired());
            session.setAttribute(PROFILE_COMPLETION_REQUIRED, profileCompletionRequired);
            rotateCsrfToken(session);
            return authenticatedRedirect(token.passwordChangeRequired(), profileCompletionRequired);
        } catch (RestClientResponseException exception) {
            model.addAttribute(ERROR_ATTRIBUTE, loginError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            model.addAttribute(ERROR_ATTRIBUTE, AUTH_SERVICE_UNAVAILABLE);
        }
        model.addAttribute(MODEL_USERNAME, safeUsername(username));
        model.addAttribute(CSRF_TOKEN, csrfToken(session));
        return LOGIN_VIEW;
    }

    @GetMapping("/password-change")
    public String passwordChangePage(HttpSession session, Model model) {
        if (!isAuthenticated(session)) {
            return LOGIN_REDIRECT;
        }
        return preparePasswordChange(session, model);
    }

    @GetMapping("/profile")
    public String profilePage(HttpSession session, Model model) {
        if (!isAuthenticated(session)) {
            return LOGIN_REDIRECT;
        }
        if (isPasswordChangeRequired(session)) {
            return PASSWORD_CHANGE_REDIRECT;
        }
        if (!isProfileCompletionRequired(session)) {
            return HOME_REDIRECT;
        }
        return prepareProfile(session, model, null, null, null);
    }

    @PostMapping("/profile")
    public String completeProfile(@RequestParam(required = false) String firstName,
                                  @RequestParam(required = false) String lastName,
                                  @RequestParam(required = false) String email,
                                  @RequestParam(required = false) String csrfToken,
                                  HttpServletRequest request,
                                  HttpServletResponse response,
                                  Model model) {
        HttpSession session = request.getSession(false);
        if (!isAuthenticated(session)) {
            return LOGIN_REDIRECT;
        }
        if (isPasswordChangeRequired(session)) {
            return PASSWORD_CHANGE_REDIRECT;
        }
        if (!isProfileCompletionRequired(session)) {
            return HOME_REDIRECT;
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            model.addAttribute(ERROR_ATTRIBUTE, "Your profile form expired. Please try again.");
            return prepareProfile(session, model, firstName, lastName, email);
        }

        try {
            UserProfile profile = new UserProfile(firstName, lastName, email);
            authApiClient.updateProfile((String) session.getAttribute(ACCESS_TOKEN), profile);
            session.setAttribute(PROFILE_COMPLETION_REQUIRED, false);
            return HOME_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            model.addAttribute(ERROR_ATTRIBUTE, profileError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            model.addAttribute(ERROR_ATTRIBUTE, AUTH_SERVICE_UNAVAILABLE);
        }
        return prepareProfile(session, model, firstName, lastName, email);
    }

    @PostMapping("/password-change")
    public String changePassword(@RequestParam(required = false) String currentPassword,
                                 @RequestParam(required = false) String newPassword,
                                 @RequestParam(required = false) String confirmPassword,
                                 @RequestParam(required = false) String csrfToken,
                                 HttpServletRequest request,
                                 HttpServletResponse response,
                                 Model model) {
        HttpSession session = request.getSession(false);
        if (!isAuthenticated(session)) {
            return LOGIN_REDIRECT;
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            model.addAttribute(ERROR_ATTRIBUTE, "Your password-change form expired. Please try again.");
            return preparePasswordChange(session, model);
        }
        if (currentPassword == null || currentPassword.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute(ERROR_ATTRIBUTE, "Enter your current password and a new password.");
            return preparePasswordChange(session, model);
        }
        if (!newPassword.equals(confirmPassword)) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute(ERROR_ATTRIBUTE, "The new password and confirmation do not match.");
            return preparePasswordChange(session, model);
        }

        try {
            String accessToken = (String) session.getAttribute(ACCESS_TOKEN);
            TokenResponse token = authApiClient.changePassword(accessToken, currentPassword, newPassword);
            if (isValidToken(token) || token.passwordChangeRequired()) {
                model.addAttribute(ERROR_ATTRIBUTE, "The password was changed, but a new sign-in token was not returned. Sign in with your new password.");
                session.invalidate();
                return LOGIN_REDIRECT + "?changed=true";
            }
            request.changeSessionId();
            storeToken(session, token);
            session.setAttribute(PASSWORD_CHANGE_REQUIRED, false);
            boolean profileCompletionRequired = requiresProfileCompletion(token.accessToken());
            session.setAttribute(PROFILE_COMPLETION_REQUIRED, profileCompletionRequired);
            rotateCsrfToken(session);
            return profileCompletionRequired ? PROFILE_REDIRECT : HOME_REDIRECT;
        } catch (RestClientResponseException exception) {
            model.addAttribute(ERROR_ATTRIBUTE, passwordChangeError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            model.addAttribute(ERROR_ATTRIBUTE, AUTH_SERVICE_UNAVAILABLE);
        }
        return preparePasswordChange(session, model);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestParam(required = false) String csrfToken,
                                       HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return redirectToWelcome(request);
        }
        if (isValidCsrfToken(session, csrfToken)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        session.invalidate();
        return redirectToWelcome(request);
    }

    private String preparePasswordChange(HttpSession session, Model model) {
        model.addAttribute(MODEL_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(HEADER_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(PASSWORD_CHANGE_REQUIRED, isPasswordChangeRequired(session));
        model.addAttribute(CSRF_TOKEN, csrfToken(session));
        try {
            PasswordValidatorParameters parameters = authApiClient.getPasswordValidatorParameters(
                    (String) session.getAttribute(ACCESS_TOKEN));
            if (parameters != null) {
                model.addAttribute("passwordPolicy", parameters);
            } else {
                model.addAttribute("passwordPolicyUnavailable", true);
            }
        } catch (RestClientException _) {
            model.addAttribute("passwordPolicyUnavailable", true);
        }
        return "password-change";
    }

    private String prepareProfile(HttpSession session, Model model, String firstName, String lastName, String email) {
        model.addAttribute(MODEL_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(HEADER_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(CSRF_TOKEN, csrfToken(session));
        model.addAttribute("firstName", firstName);
        model.addAttribute("lastName", lastName);
        model.addAttribute("email", email);
        return "user-profile";
    }

    private static ResponseEntity<Void> redirectToWelcome(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .header(HttpHeaders.LOCATION, request.getContextPath() + "/")
                .build();
    }

    private boolean requiresProfileCompletion(String accessToken) {
        try {
            return authApiClient.getProfile(accessToken) == null;
        } catch (RestClientException _) {
            return true;
        }
    }

    private static String authenticatedRedirect(boolean passwordChangeRequired, boolean profileCompletionRequired) {
        if (passwordChangeRequired) {
            return PASSWORD_CHANGE_REDIRECT;
        }
        if (profileCompletionRequired) {
            return PROFILE_REDIRECT;
        }
        return HOME_REDIRECT;
    }

    private static boolean isAuthenticated(HttpSession session) {
        if (session == null) {
            return false;
        }
        Object accessToken = session.getAttribute(ACCESS_TOKEN);
        Object expiresAt = session.getAttribute(ACCESS_TOKEN_EXPIRES_AT);
        if (accessToken instanceof String && expiresAt instanceof Instant instant && instant.isAfter(Instant.now())) {
            return true;
        }
        session.removeAttribute(USERNAME);
        session.removeAttribute(ACCESS_TOKEN);
        session.removeAttribute(ACCESS_TOKEN_EXPIRES_AT);
        session.removeAttribute(PASSWORD_CHANGE_REQUIRED);
        session.removeAttribute(PROFILE_COMPLETION_REQUIRED);
        return false;
    }

    private static void storeToken(HttpSession session, TokenResponse token) {
        session.setAttribute(ACCESS_TOKEN, token.accessToken());
        session.setAttribute(ACCESS_TOKEN_EXPIRES_AT, Instant.now().plusSeconds(token.expiresIn()));
    }

    private static boolean isPasswordChangeRequired(HttpSession session) {
        return Boolean.TRUE.equals(session.getAttribute(PASSWORD_CHANGE_REQUIRED));
    }

    private static boolean isProfileCompletionRequired(HttpSession session) {
        return Boolean.TRUE.equals(session.getAttribute(PROFILE_COMPLETION_REQUIRED));
    }

    private static boolean isValidToken(TokenResponse token) {
        return token == null || token.accessToken() == null || token.accessToken().isBlank()
                || !"Bearer".equals(token.tokenType()) || token.expiresIn() <= 0;
    }

    private static String loginError(int status) {
        return switch (status) {
            case 400 -> "Enter a valid username and password.";
            case 401 -> "The username or password is incorrect.";
            default -> "Could not sign in. Please try again.";
        };
    }

    private static String passwordChangeError(int status) {
        return switch (status) {
            case 400 -> "The new password must be different from your current password.";
            case 401 -> "The current password is incorrect or your sign-in has expired. Try again or sign in again.";
            case 422 -> "The new password does not meet the configured password policy.";
            default -> "Could not change your password. Please try again.";
        };
    }

    private static String profileError(int status) {
        return switch (status) {
            case 400 -> "Enter your first name, last name, and a valid email address.";
            default -> "Could not save your profile. Please try again.";
        };
    }

    private static String safeUsername(String username) {
        return username != null && VALID_USERNAME.matcher(username).matches() ? username : "";
    }

    private static boolean isValidCsrfToken(HttpSession session, String providedToken) {
        Object expectedToken = session.getAttribute(CSRF_TOKEN);
        return !(expectedToken instanceof String expected) || providedToken == null
                || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                providedToken.getBytes(StandardCharsets.UTF_8));
    }

    private static String csrfToken(HttpSession session) {
        Object token = session.getAttribute(CSRF_TOKEN);
        if (token instanceof String csrfToken) {
            return csrfToken;
        }
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        String csrfToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        session.setAttribute(CSRF_TOKEN, csrfToken);
        return csrfToken;
    }

    private static void rotateCsrfToken(HttpSession session) {
        session.removeAttribute(CSRF_TOKEN);
        csrfToken(session);
    }
}