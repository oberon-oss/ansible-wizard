package eu.oberon.oss.app.aw.auth.repository;

import eu.oberon.oss.app.aw.auth.model.AuthUserProfile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class AuthUserProfileRepository {

    private final JdbcTemplate jdbcTemplate;

    public AuthUserProfileRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void createProfile(long userId, AuthUserProfile profile) {
        jdbcTemplate.update("INSERT INTO auth_user_profiles (user_id, first_name, last_name, email) " +
                        "VALUES (?, ?, ?, ?)",
                userId, profile.firstName(), profile.lastName(), profile.email());
    }

    public void saveProfile(long userId, AuthUserProfile profile) {
        int updated = jdbcTemplate.update("UPDATE auth_user_profiles SET first_name = ?, last_name = ?, email = ? " +
                        "WHERE user_id = ?",
                profile.firstName(), profile.lastName(), profile.email(), userId);
        if (updated == 0) {
            createProfile(userId, profile);
        }
    }

    public Optional<AuthUserProfile> findByUserId(long userId) {
        List<AuthUserProfile> profiles = jdbcTemplate.query(
                "SELECT first_name, last_name, email FROM auth_user_profiles WHERE user_id = ?",
                (resultSet, _) -> new AuthUserProfile(resultSet.getString("first_name"),
                        resultSet.getString("last_name"), resultSet.getString("email")), userId);
        return profiles.stream().findFirst();
    }
}