package eu.oberon.oss.app.aw.db;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Testcontainers
class LiquibaseChangelogIntegrationTest {

    private static final List<String> METADATA_SETTINGS = List.of(
            "DB_METADATA_URL", "DB_METADATA_USERNAME", "DB_METADATA_PASSWORD");
    private static final Map<String, String> ORIGINAL_METADATA_SETTINGS = new HashMap<>();

    static {
        METADATA_SETTINGS.forEach(name -> ORIGINAL_METADATA_SETTINGS.put(name, System.getProperty(name)));
    }

    @Container
    private static final PostgreSQLContainer POSTGRES = createPostgresContainer();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        System.setProperty("DB_METADATA_URL", POSTGRES.getJdbcUrl());
        System.setProperty("DB_METADATA_USERNAME", POSTGRES.getUsername());
        System.setProperty("DB_METADATA_PASSWORD", POSTGRES.getPassword());
    }

    private static PostgreSQLContainer createPostgresContainer() {
        PostgreSQLContainer container = new PostgreSQLContainer("postgres:17-alpine");
        container.withDatabaseName("db_backend");
        container.withUsername("usr_liquibase");
        container.withPassword("liquibase");
        container.withInitScript("create-liquibase-schema.sql");
        return container;
    }

    @AfterAll
    static void restoreMetadataSettings() {
        ORIGINAL_METADATA_SETTINGS.forEach((name, value) -> {
            if (value == null) {
                System.clearProperty(name);
            } else {
                System.setProperty(name, value);
            }
        });
    }

    @Test
    void processesTheEmptyChangelogAgainstPostgres() {
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM liquibase.databasechangelog_backend", Integer.class));
    }
}
