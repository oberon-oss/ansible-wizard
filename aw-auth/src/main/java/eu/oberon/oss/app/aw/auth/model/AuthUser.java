package eu.oberon.oss.app.aw.auth.model;

import java.util.List;

public record AuthUser(long id, String username, String passwordHash, boolean enabled,
                       boolean mustChangePassword, List<String> roles) {

    public AuthUser {
        roles = List.copyOf(roles);
    }
}