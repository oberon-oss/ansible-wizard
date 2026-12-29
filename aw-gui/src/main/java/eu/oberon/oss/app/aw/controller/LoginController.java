package eu.oberon.oss.app.aw.controller;

import eu.oberon.oss.app.aw.auth.AuthApiClient;
import eu.oberon.oss.app.aw.auth.AuthApiClient.*;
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
import java.util.List;
import java.util.regex.Pattern;

@Controller
public class LoginController {

    private static final String MODEL_USERNAME = "username";
    private static final String ERROR_ATTRIBUTE = "error";
    private static final String LOGIN_VIEW = "login";
    private static final String LOGIN_REDIRECT = "redirect:/login";
    private static final String HOME_REDIRECT = "redirect:/";
    private static final String ADMIN_USERS_REDIRECT = "redirect:/?showUsersDialog=true";
    private static final String ADMIN_ROLES_REDIRECT = "redirect:/?showRolesDialog=true";
    private static final String PASSWORD_CHANGE_REDIRECT = "redirect:/password-change";
    private static final String PROFILE_REDIRECT = "redirect:/profile";
    private static final String USERNAME = "authenticatedUsername";
    private static final String ACCESS_TOKEN = "accessToken";
    private static final String ACCESS_TOKEN_EXPIRES_AT = "accessTokenExpiresAt";
    private static final String PASSWORD_CHANGE_REQUIRED = "passwordChangeRequired";
    private static final String PROFILE_COMPLETION_REQUIRED = "profileCompletionRequired";
    private static final String USER_ADMIN = "userAdmin";
    private static final String CSRF_TOKEN = "csrfToken";
    private static final String HEADER_USERNAME = "headerUsername";
    private static final String AUTH_SERVICE_UNAVAILABLE =
            "Could not reach the authentication service. Please try again.";
    private static final String USER_FORM_EXPIRED = "Your user form expired. Please try again.";
    private static final String ROLE_FORM_EXPIRED = "Your role form expired. Please try again.";
    private static final String ARGON2_SETTINGS_ATTRIBUTE = "argon2Settings";
    private static final String ARGON2_SETTINGS_ERROR_ATTRIBUTE = "argon2SettingsError";
    private static final String SHOW_ARGON2_SETTINGS_DIALOG_ATTRIBUTE = "showArgon2SettingsDialog";
    private static final String PASSWORD_VALIDATION_SETTINGS_ATTRIBUTE = "passwordValidationSettings";
    private static final String PASSWORD_VALIDATION_SETTINGS_ERROR_ATTRIBUTE = "passwordValidationSettingsError";
    private static final String SHOW_PASSWORD_VALIDATION_SETTINGS_DIALOG_ATTRIBUTE =
            "showPasswordValidationSettingsDialog";
    private static final String BOOTSTRAP_USERNAME = "aw-admin";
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

    @ModelAttribute("isAdmin")
    public boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && Boolean.TRUE.equals(session.getAttribute(USER_ADMIN));
    }

    @ModelAttribute("headerProfile")
    public UserProfile headerProfile(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (!isAuthenticated(session) || isPasswordChangeRequired(session) || isProfileCompletionRequired(session)) {
            return null;
        }
        try {
            return authApiClient.getProfile((String) session.getAttribute(ACCESS_TOKEN));
        } catch (RestClientException _) {
            return null;
        }
    }

    @GetMapping("/")
    public String home(@RequestParam(defaultValue = "false") boolean showUsersDialog,
                       @RequestParam(defaultValue = "false") boolean showRolesDialog,
                       HttpSession session, Model model) {
        if (!isAuthenticated(session)) {
            return "welcome";
        }
        if (isPasswordChangeRequired(session)) {
            return PASSWORD_CHANGE_REDIRECT;
        }
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        String view = prepareHome(session, model);
        if (showUsersDialog && isAdmin(session)) {
            model.addAttribute("showUsersDialog", true);
        }
        if (showRolesDialog && isAdmin(session)) {
            model.addAttribute("showRolesDialog", true);
        }
        return view;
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
            session.setAttribute(USER_ADMIN, authApiClient.hasUserAdminRole(token.accessToken()));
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

    @PostMapping("/profile/settings")
    public String updatePersonalSettings(@RequestParam(required = false) String firstName,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model, new UserProfile(firstName, lastName, email),
                    "Your personal-settings form expired. Please try again.");
        }

        try {
            authApiClient.updateProfile((String) session.getAttribute(ACCESS_TOKEN),
                    new UserProfile(firstName, lastName, email));
            return HOME_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareHome(session, model, new UserProfile(firstName, lastName, email),
                    profileError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareHome(session, model, new UserProfile(firstName, lastName, email), AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/users/create")
    public String createUser(@RequestParam(required = false) String username,
                             @RequestParam(required = false) String password,
                             @RequestParam(required = false) String firstName,
                             @RequestParam(required = false) String lastName,
                             @RequestParam(required = false) String email,
                             @RequestParam(defaultValue = "false") boolean enabled,
                             @RequestParam(required = false) List<String> roles,
                             @RequestParam(required = false) String csrfToken,
                             HttpServletRequest request,
                             HttpServletResponse response,
                             Model model) {
        AdminUserForm userForm = new AdminUserForm(username, firstName, lastName, email, enabled, roles);
        HttpSession session = request.getSession(false);
        if (!isAuthenticated(session)) {
            return LOGIN_REDIRECT;
        }
        if (isPasswordChangeRequired(session)) {
            return PASSWORD_CHANGE_REDIRECT;
        }
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminCreateUserHome(session, model, userForm, USER_FORM_EXPIRED);
        }

        try {
            authApiClient.createUser((String) session.getAttribute(ACCESS_TOKEN), username, password,
                    new CreateUserRequest(firstName, lastName, email, enabled, roles));
            return ADMIN_USERS_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminCreateUserHome(session, model, userForm,
                    createUserError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminCreateUserHome(session, model, userForm, AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/users/update")
    public String updateUser(@RequestParam(required = false) String username,
                             @RequestParam(required = false) String firstName,
                             @RequestParam(required = false) String lastName,
                             @RequestParam(required = false) String email,
                             @RequestParam(defaultValue = "false") boolean enabled,
                             @RequestParam(required = false) List<String> roles,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }
        AdminUser editedUser = new AdminUser(username, enabled, false, roles, firstName, lastName, email);
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminEditUserHome(session, model, editedUser, USER_FORM_EXPIRED);
        }

        try {
            authApiClient.updateUser((String) session.getAttribute(ACCESS_TOKEN), username,
                    new UpdateUserRequest(firstName, lastName, email, enabled, roles));
            return ADMIN_USERS_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminEditUserHome(session, model, editedUser,
                    updateUserError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminEditUserHome(session, model, editedUser, AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/users/delete")
    public String deleteUser(@RequestParam(required = false) String username,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminDeleteUserHome(session, model, username, USER_FORM_EXPIRED);
        }
        if (BOOTSTRAP_USERNAME.equals(username)) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return prepareAdminDeleteUserHome(session, model, username,
                    "The bootstrap administrator account cannot be deleted.");
        }

        try {
            authApiClient.deleteUser((String) session.getAttribute(ACCESS_TOKEN), username);
            return ADMIN_USERS_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminDeleteUserHome(session, model, username,
                    deleteUserError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminDeleteUserHome(session, model, username, AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/roles/create")
    public String createRole(@RequestParam(required = false) String name,
                             @RequestParam(required = false) String description,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminRolesHome(session, model, ROLE_FORM_EXPIRED);
        }

        try {
            authApiClient.createRole((String) session.getAttribute(ACCESS_TOKEN), new RoleRequest(name, description));
            return ADMIN_ROLES_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminRolesHome(session, model, createRoleError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminRolesHome(session, model, AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/roles/update")
    public String updateRole(@RequestParam(required = false) String originalName,
                             @RequestParam(required = false) String name,
                             @RequestParam(required = false) String description,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminRolesHome(session, model, ROLE_FORM_EXPIRED);
        }
        if ("user".equals(originalName) && !"user".equals(name)) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return prepareAdminRolesHome(session, model, "The default user role name cannot be changed.");
        }

        try {
            authApiClient.updateRole((String) session.getAttribute(ACCESS_TOKEN), originalName,
                    new RoleRequest(name, description));
            return ADMIN_ROLES_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminRolesHome(session, model, updateRoleError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminRolesHome(session, model, AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/roles/delete")
    public String deleteRole(@RequestParam(required = false) String roleName,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminRolesHome(session, model, ROLE_FORM_EXPIRED);
        }
        if ("user".equals(roleName)) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return prepareAdminRolesHome(session, model, "The default user role cannot be deleted.");
        }

        try {
            authApiClient.deleteRole((String) session.getAttribute(ACCESS_TOKEN), roleName);
            return ADMIN_ROLES_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminRolesHome(session, model, deleteRoleError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminRolesHome(session, model, AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/settings/argon")
    public String updateArgon2Settings(@RequestParam(name = "argon2_type") String argon2Type,
                                       @RequestParam(name = "argon2_version") String argon2Version,
                                       @RequestParam(name = "argon2_iterations") int argon2Iterations,
                                       @RequestParam(name = "argon2_memory_limit") int argon2MemoryLimit,
                                       @RequestParam(name = "argon2_parallelism") int argon2Parallelism,
                                       @RequestParam(name = "argon2_salt_length") int argon2SaltLength,
                                       @RequestParam(name = "argon2_hash_length") int argon2HashLength,
                                       @RequestParam(name = "argon2_character_set") String argon2CharacterSet,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }

        Argon2Settings settings = new Argon2Settings(argon2Type, argon2Version, argon2Iterations,
                argon2MemoryLimit, argon2Parallelism, argon2SaltLength, argon2HashLength, argon2CharacterSet);
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminSettingsHome(session, model, ARGON2_SETTINGS_ATTRIBUTE, settings,
                    ARGON2_SETTINGS_ERROR_ATTRIBUTE, SHOW_ARGON2_SETTINGS_DIALOG_ATTRIBUTE,
                    "Your settings form expired. Please try again.");
        }

        try {
            authApiClient.updateArgon2Settings((String) session.getAttribute(ACCESS_TOKEN), settings);
            return HOME_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminSettingsHome(session, model, ARGON2_SETTINGS_ATTRIBUTE, settings,
                    ARGON2_SETTINGS_ERROR_ATTRIBUTE, SHOW_ARGON2_SETTINGS_DIALOG_ATTRIBUTE,
                    adminSettingsError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminSettingsHome(session, model, ARGON2_SETTINGS_ATTRIBUTE, settings,
                    ARGON2_SETTINGS_ERROR_ATTRIBUTE, SHOW_ARGON2_SETTINGS_DIALOG_ATTRIBUTE, AUTH_SERVICE_UNAVAILABLE);
        }
    }

    @PostMapping("/admin/settings/password-validation")
    public String savePasswordValidationSettings(
            @RequestParam(name = "minimum_password_length") int minimumPasswordLength,
            @RequestParam(name = "maximum_password_length") int maximumPasswordLength,
            @RequestParam(name = "minimum_lowercase_characters") int minimumLowercaseCharacters,
            @RequestParam(name = "minimum_uppercase_characters") int minimumUppercaseCharacters,
            @RequestParam(name = "minimum_numeric_characters") int minimumNumericCharacters,
            @RequestParam(name = "minimum_special_characters") int minimumSpecialCharacters,
            @RequestParam(name = "lower_case_characters") String lowerCaseCharacters,
            @RequestParam(name = "upper_case_characters") String upperCaseCharacters,
            @RequestParam(name = "digits_characters") String digitsCharacters,
            @RequestParam(name = "symbols_characters") String symbolsCharacters,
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
        if (isProfileCompletionRequired(session)) {
            return PROFILE_REDIRECT;
        }
        if (!isAdmin(session)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareHome(session, model);
        }

        PasswordValidatorParameters settings = new PasswordValidatorParameters(minimumPasswordLength,
                maximumPasswordLength, minimumLowercaseCharacters, minimumUppercaseCharacters,
                minimumNumericCharacters, minimumSpecialCharacters, lowerCaseCharacters,
                upperCaseCharacters, digitsCharacters, symbolsCharacters);
        if (isValidCsrfToken(session, csrfToken)) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return prepareAdminSettingsHome(session, model, PASSWORD_VALIDATION_SETTINGS_ATTRIBUTE, settings,
                    PASSWORD_VALIDATION_SETTINGS_ERROR_ATTRIBUTE, SHOW_PASSWORD_VALIDATION_SETTINGS_DIALOG_ATTRIBUTE,
                    "Your settings form expired. Please try again.");
        }

        try {
            authApiClient.savePasswordValidatorParameters((String) session.getAttribute(ACCESS_TOKEN), settings);
            return HOME_REDIRECT;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                session.invalidate();
                return LOGIN_REDIRECT;
            }
            return prepareAdminSettingsHome(session, model, PASSWORD_VALIDATION_SETTINGS_ATTRIBUTE, settings,
                    PASSWORD_VALIDATION_SETTINGS_ERROR_ATTRIBUTE, SHOW_PASSWORD_VALIDATION_SETTINGS_DIALOG_ATTRIBUTE,
                    adminSettingsError(exception.getStatusCode().value()));
        } catch (RestClientException _) {
            return prepareAdminSettingsHome(session, model, PASSWORD_VALIDATION_SETTINGS_ATTRIBUTE, settings,
                    PASSWORD_VALIDATION_SETTINGS_ERROR_ATTRIBUTE, SHOW_PASSWORD_VALIDATION_SETTINGS_DIALOG_ATTRIBUTE,
                    AUTH_SERVICE_UNAVAILABLE);
        }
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
            session.setAttribute(USER_ADMIN, authApiClient.hasUserAdminRole(token.accessToken()));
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

    private String prepareHome(HttpSession session, Model model, UserProfile profile, String error) {
        prepareHome(session, model);
        model.addAttribute("headerProfile", profile);
        model.addAttribute("profileSettingsError", error);
        return "home";
    }

    private String prepareHome(HttpSession session, Model model) {
        model.addAttribute(MODEL_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(HEADER_USERNAME, session.getAttribute(USERNAME));
        model.addAttribute(CSRF_TOKEN, csrfToken(session));
        if (isAdmin(session)) {
            loadAdminSettings(session, model);
            loadAdminUsers(session, model);
            loadAdminRoles(session, model);
        }
        return "home";
    }

    private String prepareAdminCreateUserHome(HttpSession session, Model model, AdminUserForm userForm, String error) {
        prepareHome(session, model);
        model.addAttribute("newUserUsername", userForm.username());
        model.addAttribute("newUserFirstName", userForm.firstName());
        model.addAttribute("newUserLastName", userForm.lastName());
        model.addAttribute("newUserEmail", userForm.email());
        model.addAttribute("newUserEnabled", userForm.enabled());
        model.addAttribute("newUserRoles", userForm.roles());
        model.addAttribute("newUserError", error);
        model.addAttribute("showCreateUserDialog", true);
        return "home";
    }

    private String prepareAdminEditUserHome(HttpSession session, Model model, AdminUser user, String error) {
        prepareHome(session, model);
        model.addAttribute("editUser", user);
        model.addAttribute("editUserRoles", user.roles());
        model.addAttribute("editUserError", error);
        model.addAttribute("showEditUserDialog", true);
        return "home";
    }

    private String prepareAdminDeleteUserHome(HttpSession session, Model model, String username, String error) {
        prepareHome(session, model);
        model.addAttribute("deleteUserUsername", username);
        model.addAttribute("deleteUserError", error);
        model.addAttribute("showDeleteUserDialog", true);
        return "home";
    }

    private String prepareAdminRolesHome(HttpSession session, Model model, String error) {
        prepareHome(session, model);
        model.addAttribute("adminRolesError", error);
        model.addAttribute("showRolesDialog", true);
        return "home";
    }

    private String prepareAdminSettingsHome(HttpSession session, Model model, String settingsAttribute,
                                            Object settings, String errorAttribute, String showDialogAttribute,
                                            String error) {
        prepareHome(session, model);
        model.addAttribute(settingsAttribute, settings);
        model.addAttribute(errorAttribute, error);
        model.addAttribute(showDialogAttribute, true);
        return "home";
    }

    private void loadAdminSettings(HttpSession session, Model model) {
        String accessToken = (String) session.getAttribute(ACCESS_TOKEN);
        try {
            Argon2Settings settings = authApiClient.getArgon2Settings(accessToken);
            if (settings != null) {
                model.addAttribute(ARGON2_SETTINGS_ATTRIBUTE, settings);
            } else {
                model.addAttribute(ARGON2_SETTINGS_ERROR_ATTRIBUTE, "Could not load Argon2 settings. Please try again.");
            }
        } catch (RestClientException _) {
            model.addAttribute(ARGON2_SETTINGS_ERROR_ATTRIBUTE, "Could not load Argon2 settings. Please try again.");
        }
        try {
            PasswordValidatorParameters settings = authApiClient.getPasswordValidatorParameters(accessToken);
            if (settings != null) {
                model.addAttribute(PASSWORD_VALIDATION_SETTINGS_ATTRIBUTE, settings);
            } else {
                model.addAttribute(PASSWORD_VALIDATION_SETTINGS_ERROR_ATTRIBUTE,
                        "Could not load password validation settings. Please try again.");
            }
        } catch (RestClientException _) {
            model.addAttribute(PASSWORD_VALIDATION_SETTINGS_ERROR_ATTRIBUTE,
                    "Could not load password validation settings. Please try again.");
        }
    }

    private void loadAdminUsers(HttpSession session, Model model) {
        try {
            model.addAttribute("adminUsers", authApiClient.listUsers((String) session.getAttribute(ACCESS_TOKEN)));
        } catch (RestClientException _) {
            model.addAttribute("adminUsers", java.util.List.of());
            model.addAttribute("adminUsersError", "Could not load users. Please try again.");
        }
    }

    private void loadAdminRoles(HttpSession session, Model model) {
        try {
            model.addAttribute("adminRoles", authApiClient.listRoles((String) session.getAttribute(ACCESS_TOKEN)));
        } catch (RestClientException _) {
            model.addAttribute("adminRoles", List.of());
            model.addAttribute("adminRolesError", "Could not load roles. Please try again.");
        }
    }

    private static boolean isAdmin(HttpSession session) {
        return session != null && Boolean.TRUE.equals(session.getAttribute(USER_ADMIN));
    }

    private static String adminSettingsError(int status) {
        return status == HttpStatus.BAD_REQUEST.value()
                ? "Some settings are invalid. Check the values and try again."
                : "Could not save settings. Please try again.";
    }

    private static String createUserError(int status) {
        return switch (status) {
            case 400 -> "Check the username, profile details, and password, then try again.";
            case 409 -> "A user with that username already exists.";
            case 422 -> "The initial password does not meet the configured password rules.";
            default -> "Could not create the user. Please try again.";
        };
    }

    private static String updateUserError(int status) {
        return switch (status) {
            case 400 -> "Check the profile details and try again.";
            case 409 -> "The last enabled administrator cannot be disabled or demoted.";
            default -> "Could not update the user. Please try again.";
        };
    }

    private static String deleteUserError(int status) {
        return switch (status) {
            case 400 -> "The bootstrap administrator account cannot be deleted.";
            case 404 -> "The user no longer exists.";
            case 409 -> "The last enabled administrator cannot be deleted.";
            default -> "Could not delete the user. Please try again.";
        };
    }

    private static String createRoleError(int status) {
        return switch (status) {
            case 400 -> "Check the role name and description, then try again.";
            case 409 -> "A role with that name already exists.";
            default -> "Could not create the role. Please try again.";
        };
    }

    private static String updateRoleError(int status) {
        return switch (status) {
            case 400 -> "The default user role name cannot be changed, or the role details are invalid.";
            case 404 -> "The role no longer exists.";
            case 409 -> "A role with that name already exists.";
            default -> "Could not update the role. Please try again.";
        };
    }

    private static String deleteRoleError(int status) {
        return switch (status) {
            case 400 -> "The default user role cannot be deleted.";
            case 404 -> "The role no longer exists.";
            case 409 -> "This role is assigned to one or more users and cannot be deleted.";
            default -> "Could not delete the role. Please try again.";
        };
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

    private record AdminUserForm(String username, String firstName, String lastName, String email, boolean enabled,
                                 List<String> roles) {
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
        session.removeAttribute(USER_ADMIN);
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