package eu.oberon.oss.app.aw.auth.repository;

import eu.oberon.oss.app.aw.auth.model.AuthRole;
import eu.oberon.oss.app.aw.auth.model.AuthUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class AuthUserRepository {

    private final JdbcTemplate jdbcTemplate;

    public AuthUserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void ensureRole(String role, String description) {
        jdbcTemplate.update("INSERT INTO auth_roles (name, description) VALUES (?, ?) " +
                "ON CONFLICT (name) DO UPDATE SET description = EXCLUDED.description " +
                "WHERE auth_roles.description = ''", role, description);
    }

    public boolean existsByUsername(String username) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM auth_users WHERE username = ?)", Boolean.class, username));
    }

    public Optional<AuthUser> findByUsername(String username) {
        List<AuthUser> users = jdbcTemplate.query(
                "SELECT id, username, password_hash, enabled, must_change_password " +
                        "FROM auth_users WHERE username = ?",
                (resultSet, _) -> new AuthUser(resultSet.getLong("id"), resultSet.getString("username"),
                        resultSet.getString("password_hash"), resultSet.getBoolean("enabled"),
                        resultSet.getBoolean("must_change_password"), List.of()), username);
        return users.stream().findFirst().map(this::withRoles);
    }

    public List<AuthUser> findAll() {
        List<AuthUser> users = jdbcTemplate.query(
                "SELECT id, username, password_hash, enabled, must_change_password " +
                        "FROM auth_users ORDER BY username",
                (resultSet, _) -> new AuthUser(resultSet.getLong("id"), resultSet.getString("username"),
                        resultSet.getString("password_hash"), resultSet.getBoolean("enabled"),
                        resultSet.getBoolean("must_change_password"), List.of()));
        return users.stream().map(this::withRoles).toList();
    }

    public long createUser(String username, String passwordHash, boolean enabled,
                           boolean mustChangePassword, List<String> roles) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO auth_users (username, password_hash, enabled, must_change_password) " +
                            "VALUES (?, ?, ?, ?)", new String[]{"id"});
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            statement.setBoolean(3, enabled);
            statement.setBoolean(4, mustChangePassword);
            return statement;
        }, keyHolder);
        Number id = keyHolder.getKey();
        if (id == null) {
            throw new IllegalStateException("The database did not return the new user id");
        }
        replaceRoles(id.longValue(), roles);
        return id.longValue();
    }

    public void replaceRoles(long userId, List<String> roles) {
        jdbcTemplate.update("DELETE FROM auth_user_roles WHERE user_id = ?", userId);
        roles.forEach(role -> jdbcTemplate.update(
                "INSERT INTO auth_user_roles (user_id, role_id) " +
                        "SELECT ?, id FROM auth_roles WHERE name = ?", userId, role));
    }

    public void updateEnabled(long userId, boolean enabled) {
        jdbcTemplate.update("UPDATE auth_users SET enabled = ? WHERE id = ?", enabled, userId);
    }

    public void deleteById(long userId) {
        jdbcTemplate.update("DELETE FROM auth_users WHERE id = ?", userId);
    }

    public void updatePassword(long userId, String passwordHash, boolean mustChangePassword) {
        jdbcTemplate.update("UPDATE auth_users SET password_hash = ?, must_change_password = ? WHERE id = ?",
                passwordHash, mustChangePassword, userId);
    }

    public int countEnabledUsersWithRole(String role) {
        Integer i = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auth_users u " +
                        "JOIN auth_user_roles ur ON ur.user_id = u.id " +
                        "JOIN auth_roles r ON r.id = ur.role_id " +
                        "WHERE u.enabled = true AND r.name = ?", Integer.class, role);
        return i == null ? 0 : i;
    }

    public int countUsersWithRole(String role) {
        Integer i = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auth_user_roles ur " +
                        "JOIN auth_roles r ON r.id = ur.role_id WHERE r.name = ?", Integer.class, role);
        return i == null ? 0 : i;
    }

    public List<String> findRoleNames() {
        return jdbcTemplate.query("SELECT name FROM auth_roles ORDER BY name",
                (resultSet, _) -> resultSet.getString("name"));
    }

    public List<AuthRole> findAllRoles() {
        return jdbcTemplate.query("SELECT r.name, r.description, " +
                        "(SELECT COUNT(*) FROM auth_user_roles ur WHERE ur.role_id = r.id) AS user_count " +
                        "FROM auth_roles r ORDER BY r.name",
                (resultSet, _) -> new AuthRole(resultSet.getString("name"), resultSet.getString("description"),
                        resultSet.getInt("user_count")));
    }

    public Optional<AuthRole> findRoleByName(String name) {
        List<AuthRole> roles = jdbcTemplate.query("SELECT r.name, r.description, " +
                        "(SELECT COUNT(*) FROM auth_user_roles ur WHERE ur.role_id = r.id) AS user_count " +
                        "FROM auth_roles r WHERE r.name = ?",
                (resultSet, _) -> new AuthRole(resultSet.getString("name"), resultSet.getString("description"),
                        resultSet.getInt("user_count")), name);
        return roles.stream().findFirst();
    }

    public void createRole(String name, String description) {
        jdbcTemplate.update("INSERT INTO auth_roles (name, description) VALUES (?, ?)", name, description);
    }

    public int updateRole(String currentName, String name, String description) {
        return jdbcTemplate.update("UPDATE auth_roles SET name = ?, description = ? WHERE name = ?",
                name, description, currentName);
    }

    public int deleteRoleIfUnused(String name) {
        return jdbcTemplate.update("DELETE FROM auth_roles r WHERE r.name = ? " +
                "AND NOT EXISTS (SELECT 1 FROM auth_user_roles ur WHERE ur.role_id = r.id)", name);
    }

    private AuthUser withRoles(AuthUser user) {
        List<String> roles = jdbcTemplate.query(
                "SELECT r.name FROM auth_roles r " +
                        "JOIN auth_user_roles ur ON ur.role_id = r.id " +
                        "WHERE ur.user_id = ? ORDER BY r.name",
                (resultSet, _) -> resultSet.getString("name"), user.id());
        return new AuthUser(user.id(), user.username(), user.passwordHash(), user.enabled(),
                user.mustChangePassword(), roles);
    }
}