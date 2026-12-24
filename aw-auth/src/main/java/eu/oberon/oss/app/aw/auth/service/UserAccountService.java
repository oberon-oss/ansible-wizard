package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class UserAccountService {

    public static final String USER_ROLE = "user";
    public static final String USER_ADMIN_ROLE = "user-admin";

    private static final Set<String> SUPPORTED_ROLES = Set.of(USER_ROLE, USER_ADMIN_ROLE);
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,64}");
    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_BYTES = 72;

    private final AuthUserRepository authUserRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAccountService(AuthUserRepository authUserRepository, PasswordEncoder passwordEncoder) {
        this.authUserRepository = authUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        return authUserRepository.findAll().stream().map(UserAccountService::toResponse).toList();
    }

    @Transactional
    public UserResponse createUser(String username, String password, List<String> roles) {
        validateUsername(username);
        validatePassword(password);
        List<String> assignedRoles = roles == null ? List.of(USER_ROLE) : validateRoles(roles);
        try {
            authUserRepository.createUser(username, passwordEncoder.encode(password), true, true,
                    assignedRoles);
            return toResponse(authUserRepository.findByUsername(username).orElseThrow(() ->
                    new IllegalStateException("The newly created user could not be loaded")));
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
            validatePassword(password);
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
        return toResponse(requireUser(username));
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
        validatePassword(newPassword);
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

    private static void validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Password must be at least 12 characters and no more than 72 UTF-8 bytes");
        }
    }

    private static UserResponse toResponse(AuthUser user) {
        return new UserResponse(user.username(), user.enabled(), user.mustChangePassword(), user.roles());
    }

    public record UserResponse(String username, boolean enabled, boolean mustChangePassword, List<String> roles) {
    }
}