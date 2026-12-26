package eu.oberon.oss.app.aw.auth.model;

import java.util.List;

/**
 * Describes a user that has access to the Ansible wizard application.
 *
 * @param id                 the user's unique identifier
 * @param username           the user's username
 * @param passwordHash       the user's password hash
 * @param enabled            whether the user is enabled
 * @param mustChangePassword whether the user must change their password
 * @param roles              the user's roles
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
public record AuthUser(long id, String username, String passwordHash, boolean enabled,
                       boolean mustChangePassword, List<String> roles) {

    public AuthUser {
        roles = List.copyOf(roles);
    }
}