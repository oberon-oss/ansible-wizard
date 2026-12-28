package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.PassayPasswordValidator;
import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.model.AuthUserProfile;
import eu.oberon.oss.app.aw.auth.repository.AuthUserProfileRepository;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class UserAccountService {

    public static final String USER_ROLE = "user";
    public static final String USER_ADMIN_ROLE = "user-admin";

    private static final Set<String> SUPPORTED_ROLES = Set.of(USER_ROLE, USER_ADMIN_ROLE);
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,64}");
    private final AuthUserRepository authUserRepository;
    private final AuthUserProfileRepository authUserProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final PassayPasswordValidator passwordValidator;

    public UserAccountService(AuthUserRepository authUserRepository,
                              AuthUserProfileRepository authUserProfileRepository, PasswordEncoder passwordEncoder,
                              PassayPasswordValidator passwordValidator) {
        this.authUserRepository = authUserRepository;
        this.authUserProfileRepository = authUserProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordValidator = passwordValidator;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        return authUserRepository.findAll().stream()
                .map(user -> toResponse(user, authUserProfileRepository.findByUserId(user.id()).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public AuthUserProfile getProfile(String username) {
        AuthUser user = requireUser(username);
        return authUserProfileRepository.findByUserId(user.id()).orElse(null);
    }

    @Transactional
    public AuthUserProfile updateProfile(String username, String firstName, String lastName, String email) {
        AuthUser user = requireUser(username);
        AuthUserProfile profile = validateProfile(firstName, lastName, email);
        authUserProfileRepository.saveProfile(user.id(), profile);
        return profile;
    }

    @Transactional
    public UserResponse createUser(String username, String password, String firstName, String lastName, String email,
                                   List<String> roles) {
        validateUsername(username);
        AuthUserProfile profile = validateProfile(firstName, lastName, email);
        passwordValidator.validate(password);
        List<String> assignedRoles = roles == null ? List.of(USER_ROLE) : validateRoles(roles);
        try {
            long userId = authUserRepository.createUser(username, passwordEncoder.encode(password), true, true,
                    assignedRoles);
            authUserProfileRepository.createProfile(userId, profile);
            AuthUser user = authUserRepository.findByUsername(username).orElseThrow(() ->
                    new IllegalStateException("The newly created user could not be loaded"));
            return toResponse(user, profile);
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists", exception);
        }
    }

    @Transactional
    public UserResponse updateUser(String username, List<String> roles, Boolean enabled, String password) {
        AuthUser user = requireUser(username);
        if (roles == null && enabled == null && password == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one user field must be provided");
        }
        List<String> assignedRoles = roles == null ? user.roles() : validateRoles(roles);
        if (password != null) {
            passwordValidator.validate(password);
        }
        boolean updatedEnabled = enabled == null ? user.enabled() : enabled;
        boolean retainsAdminRole = updatedEnabled && assignedRoles.contains(USER_ADMIN_ROLE);
        if (user.enabled() && user.roles().contains(USER_ADMIN_ROLE) && !retainsAdminRole
                && authUserRepository.countEnabledUsersWithRole(USER_ADMIN_ROLE) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The last enabled user-admin account cannot be disabled or demoted");
        }

        if (roles != null) {
            authUserRepository.replaceRoles(user.id(), assignedRoles);
        }
        if (enabled != null) {
            authUserRepository.updateEnabled(user.id(), enabled);
        }
        if (password != null) {
            authUserRepository.updatePassword(user.id(), passwordEncoder.encode(password), true);
        }
        AuthUser updatedUser = requireUser(username);
        return toResponse(updatedUser, authUserProfileRepository.findByUserId(updatedUser.id()).orElse(null));
    }

    @Transactional
    public void disableUser(String username) {
        AuthUser user = requireUser(username);
        if (user.enabled() && user.roles().contains(USER_ADMIN_ROLE)
                && authUserRepository.countEnabledUsersWithRole(USER_ADMIN_ROLE) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The last enabled user-admin account cannot be disabled");
        }
        authUserRepository.updateEnabled(user.id(), false);
    }

    @Transactional(readOnly = true)
    public List<String> listRoles() {
        return authUserRepository.findRoleNames();
    }

    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        AuthUser user = requireUser(username);
        if (!user.enabled() || currentPassword == null || currentPassword.isBlank()
                || !passwordEncoder.matches(currentPassword, user.passwordHash())) {
            throw new BadCredentialsException("Invalid username or password");
        }
        passwordValidator.validate(newPassword);
        if (passwordEncoder.matches(newPassword, user.passwordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must differ from current password");
        }
        authUserRepository.updatePassword(user.id(), passwordEncoder.encode(newPassword), false);
    }

    private AuthUser requireUser(String username) {
        return authUserRepository.findByUsername(username).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private static List<String> validateRoles(List<String> roles) {
        if (roles.isEmpty() || roles.stream().anyMatch(role -> role == null || !SUPPORTED_ROLES.contains(role))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Roles must include at least one supported role: " + SUPPORTED_ROLES);
        }
        return roles.stream().distinct().toList();
    }

    private static void validateUsername(String username) {
        if (username == null || !USERNAME.matcher(username).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Username must be 3 to 64 characters using letters, numbers, '.', '_' or '-'");
        }
    }

    private static AuthUserProfile validateProfile(String firstName, String lastName, String email) {
        if (firstName == null || firstName.isBlank() || firstName.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "First name is required and must be at most 100 characters");
        }
        if (lastName == null || lastName.isBlank() || lastName.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Last name is required and must be at most 100 characters");
        }
        if (email == null || email.isBlank() || email.length() > 254 || !isValidEmail(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A valid email address of at most 254 characters is required");
        }
        return new AuthUserProfile(firstName, lastName, email);
    }

    private static boolean isValidEmail(String email) {
        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex != email.lastIndexOf('@')) {
            return false;
        }
        int lastDotIndex = email.lastIndexOf('.');
        if (lastDotIndex <= atIndex + 1 || lastDotIndex == email.length() - 1) {
            return false;
        }
        for (int index = 0; index < email.length(); index++) {
            if (isRegexWhitespace(email.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isRegexWhitespace(char character) {
        return character == ' ' || character == '\t' || character == '\n' || character == '\u000B'
                || character == '\f' || character == '\r';
    }


    private static UserResponse toResponse(AuthUser user, AuthUserProfile profile) {
        return new UserResponse(user.username(), user.enabled(), user.mustChangePassword(), user.roles(),
                profile == null ? null : profile.firstName(),
                profile == null ? null : profile.lastName(),
                profile == null ? null : profile.email());
    }

    public record UserResponse(String username, boolean enabled, boolean mustChangePassword, List<String> roles,
                               String firstName, String lastName, String email) {
    }
}