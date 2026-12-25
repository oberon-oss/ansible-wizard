package eu.oberon.oss.app.aw.auth.repository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthUserRepositoryTest {

    @Test
    void createUserRequestsOnlyTheIdAsGeneratedKey() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        try (Connection connection = mock(Connection.class)) {
            PreparedStatement statement = mock(PreparedStatement.class);
            AtomicReference<String[]> generatedColumns = new AtomicReference<>();
            when(connection.prepareStatement(anyString(), any(String[].class))).thenAnswer(invocation -> {
                generatedColumns.set(invocation.getArgument(1));
                return statement;
            });

            //noinspection MagicConstant : Statement.RETURN_GENERATED_KEYS instead of eq(Statement.RETURN_GENERATED_KEYS) cause the test to fail
            when(connection.prepareStatement(anyString(), eq(Statement.RETURN_GENERATED_KEYS))).thenReturn(statement);
            doAnswer(invocation -> {
                PreparedStatementCreator creator = invocation.getArgument(0);
                creator.createPreparedStatement(connection);
                KeyHolder keyHolder = invocation.getArgument(1);
                Map<String, Object> keys = generatedColumns.get() == null
                        ? Map.of(
                        "id", 3L,
                        "username", "aw-admin",
                        "password_hash", "hash",
                        "enabled", true,
                        "must_change_password", true)
                        : Map.of("id", 3L);
                keyHolder.getKeyList().add(keys);
                return 1;
            }).when(jdbcTemplate).update(any(PreparedStatementCreator.class), any(KeyHolder.class));
            when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

            AuthUserRepository repository = new AuthUserRepository(jdbcTemplate);
            long id = repository.createUser("aw-admin", "hash", true, true, java.util.List.of());

            assertArrayEquals(new String[]{"id"}, generatedColumns.get());
            assertEquals(3L, id);
        }
    }
}