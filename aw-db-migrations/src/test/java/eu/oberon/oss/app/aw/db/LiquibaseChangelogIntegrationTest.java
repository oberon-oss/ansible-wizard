package eu.oberon.oss.app.aw.db;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Testcontainers
class LiquibaseChangelogIntegrationTest {

    private static final Map<String, String> DATABASE_OWNERS = Map.of(
            "db_backend", "usr_backend",
            "db_gui", "usr_gui",
            "db_auth", "usr_auth");

    @Container
    private static final PostgreSQLContainer POSTGRES = createPostgresContainer();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MigrationRunner migrationRunner;

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> jdbcUrl("postgres"));
        registry.add("spring.datasource.username", () -> "liquibase");
        registry.add("spring.datasource.password", () -> "liquibase");
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("spring.liquibase.change-log.backend",
                () -> "classpath:db/changelog/db.changelog-test.xml");
        registry.add("spring.liquibase.change-log.gui", () -> "classpath:db/changelog/db.changelog-test.xml");
        registry.add("spring.liquibase.change-log.auth", () -> "classpath:db/changelog/db.changelog-test.xml");
    }

    private static PostgreSQLContainer createPostgresContainer() {
        PostgreSQLContainer container = new PostgreSQLContainer("postgres:17-alpine");
        container.withDatabaseName("postgres");
        container.withUsername("postgres");
        container.withPassword("postgres");
        container.withEnv("USR_BACKEND_PASSWORD", "backend");
        container.withEnv("USR_GUI_PASSWORD", "gui");
        container.withEnv("USR_AUTH_PASSWORD", "auth");
        container.withEnv("LIQUIBASE_PASSWORD", "liquibase");
        container.withCopyFileToContainer(
                MountableFile.forHostPath(Path.of("..", "aw-db-postgres", "docker-entrypoint-initdb.d",
                        "10-create-databases.sh").toAbsolutePath().normalize()),
                "/docker-entrypoint-initdb.d/10-create-databases.sh");
        return container;
    }

    private static String jdbcUrl(String database) {
        String baseUrl = POSTGRES.getJdbcUrl();
        return baseUrl.substring(0, baseUrl.lastIndexOf('/') + 1) + database;
    }

    @Test
    void migrationRunnerUsesTheCentralLiquibaseConnection() {
        assertEquals("liquibase", jdbcTemplate.queryForObject("SELECT session_user", String.class));
        assertEquals("liquibase", jdbcTemplate.queryForObject("SELECT current_user", String.class));
        assertEquals("liquibase", jdbcTemplate.queryForObject(
                "SELECT tableowner FROM pg_tables " +
                        "WHERE schemaname = 'public' AND tablename = 'databasechangelog'", String.class));
    }

    @Test
    void createsOneCentralTrackingPairAndTracksEachTargetSeparately() throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl("postgres"), "postgres", "postgres")) {
            assertEquals(2, tableCount(connection));
            assertEquals(3, queryInt(connection,
                    "SELECT COUNT(*) FROM public.databasechangelog WHERE target_database IN " +
                            "('db_backend', 'db_gui', 'db_auth')"));
            assertEquals(3, queryInt(connection,
                    "SELECT COUNT(DISTINCT target_database) FROM public.databasechangelog"));
        }

        for (Map.Entry<String, String> database : DATABASE_OWNERS.entrySet()) {
            try (Connection connection = DriverManager.getConnection(
                    jdbcUrl(database.getKey()), "postgres", "postgres")) {
                assertEquals(0, tableCount(connection));
                assertEquals(database.getValue(), queryString(connection,
                        "SELECT tableowner FROM pg_tables WHERE schemaname = 'public' " +
                                "AND tablename = 'migration_probe'"));
            }
        }
    }

    @Test
    void rerunningMigrationsDoesNotDuplicateCentralHistory() throws Exception {
        migrationRunner.migrate();

        try (Connection connection = DriverManager.getConnection(jdbcUrl("postgres"), "postgres", "postgres")) {
            assertEquals(3, queryInt(connection, "SELECT COUNT(*) FROM public.databasechangelog"));
        }
    }

    private static int tableCount(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery(
                     "SELECT COUNT(*) FROM pg_tables WHERE schemaname = 'public' " +
                             "AND tablename IN ('databasechangelog', 'databasechangeloglock')")) {
            result.next();
            return result.getInt(1);
        }
    }

    private static int queryInt(Connection connection, String query) throws SQLException {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(query)) {
            result.next();
            return result.getInt(1);
        }
    }

    @Test
    void databaseOwnersCanAccessOnlyTheirOwnedDatabase() throws SQLException {
        for (Map.Entry<String, String> owner : DATABASE_OWNERS.entrySet()) {
            String password = owner.getValue().substring("usr_".length());
            for (String database : DATABASE_OWNERS.keySet()) {
                if (owner.getKey().equals(database)) {
                    try (var _ = DriverManager.getConnection(
                            jdbcUrl(database), owner.getValue(), password)) {
                        // The owner must be able to connect to its database.
                    }
                } else {
                    assertThrows(SQLException.class, () -> {
                        try (var _ = DriverManager.getConnection(
                                jdbcUrl(database), owner.getValue(), password)) {
                            // An owner must not be able to connect to another database.
                        }
                    });
                }
            }
        }
    }

    @Test
    @SuppressWarnings("java:S9142")
    void liquibaseCanMaintainEachDatabaseAsItsOwner() throws SQLException {
        for (Map.Entry<String, String> owner : DATABASE_OWNERS.entrySet()) {
            try (Connection connection = DriverManager.getConnection(
                    jdbcUrl(owner.getKey()), "liquibase", "liquibase")) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT set_config('role', ?, false)")) {
                        statement.setString(1, owner.getValue());
                        statement.execute();
                    }
                    assertEquals("liquibase", queryString(connection, "SELECT session_user"));
                    assertEquals(owner.getValue(), queryString(connection, "SELECT current_user"));
                    try (var statement = connection.createStatement()) {
                        statement.execute("CREATE TABLE public.liquibase_access_test (id integer)");
                    }
                    assertEquals(owner.getValue(), queryString(connection,
                            "SELECT tableowner FROM pg_tables " +
                                    "WHERE schemaname = 'public' AND tablename = 'liquibase_access_test'"));
                } finally {
                    connection.rollback();
                }
            }
        }
    }

    private static String queryString(Connection connection, String query) throws SQLException {
        try (var statement = connection.createStatement()) {
            return queryString(statement, query);
        }
    }

    private static String queryString(java.sql.Statement statement, String query) throws SQLException {
        try (var result = statement.executeQuery(query)) {
            result.next();
            return result.getString(1);
        }
    }
}
