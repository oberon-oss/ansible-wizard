package eu.oberon.oss.app.aw.db;

import jakarta.annotation.Nullable;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
public class MigrationRunner implements ApplicationRunner {

    private static final Map<String, String> DATABASE_OWNERS;

    static {
        Map<String, String> databaseOwners = new LinkedHashMap<>();
        databaseOwners.put("db_backend", "usr_backend");
        databaseOwners.put("db_gui", "usr_gui");
        databaseOwners.put("db_auth", "usr_auth");
        DATABASE_OWNERS = Collections.unmodifiableMap(databaseOwners);
    }

    private final DataSource centralDataSource;
    private final Environment environment;

    public MigrationRunner(DataSource centralDataSource, Environment environment) {
        this.centralDataSource = centralDataSource;
        this.environment = environment;
    }

    @Override
    public void run(@Nullable ApplicationArguments  args) throws Exception {
        migrate();
    }

    public void migrate() throws LiquibaseException, SQLException {
        CentralLiquibaseDatabase.setDataSource(centralDataSource);

        String selectedDatabase = environment.getProperty("DB_TARGET_DATABASE");
        if (selectedDatabase != null && !DATABASE_OWNERS.containsKey(selectedDatabase)) {
            throw new IllegalArgumentException("Unsupported migration database: " + selectedDatabase);
        }
        String host = environment.getProperty("DB_HOST", "localhost");
        String port = environment.getProperty("DB_PORT", "5432");
        String username = environment.getProperty("SPRING_DATASOURCE_USERNAME", "liquibase");
        String password = environment.getProperty("SPRING_DATASOURCE_PASSWORD",
                environment.getProperty("DB_MIGRATIONS_PASSWORD", "liquibase"));
        try {
            for (Map.Entry<String, String> database : DATABASE_OWNERS.entrySet()) {
                if (selectedDatabase != null && !selectedDatabase.equals(database.getKey())) {
                    continue;
                }
                try {
                    String changeLog = changeLogForDatabase(database.getKey());
                    LOGGER.info("Starting Liquibase migration for {} using {}", database.getKey(), changeLog);
                    runAgainstDatabase(database.getKey(), database.getValue(), host, port,
                            username, password, changeLog);
                    LOGGER.info("Liquibase migration completed for {}", database.getKey());
                } finally {
                    CentralLiquibaseDatabase.closeAll();
                }
            }
        } finally {
            CentralLiquibaseDatabase.closeAll();
        }
    }

    private String changeLogForDatabase(String databaseName) {
        String moduleName = databaseName.substring("db_".length());
        return environment.getProperty("spring.liquibase.change-log." + moduleName,
                "classpath:db/changelog-" + moduleName + "/db.changelog-master.xml");
    }

    private void runAgainstDatabase(String databaseName, String owner, String host, String port,
                                    String username, String password, String changeLog)
            throws SQLException, LiquibaseException {
        String url = "jdbc:postgresql://" + host + ":" + port + "/" + databaseName;
        String resourcePath = changeLog.startsWith("classpath:")
                ? changeLog.substring("classpath:".length())
                : changeLog;
        try (Connection connection = DriverManager.getConnection(url, username, password)) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT set_config('role', ?, false)")) {
                statement.setString(1, owner);
                statement.execute();
            }

            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (database; ClassLoaderResourceAccessor resourceAccessor = new ClassLoaderResourceAccessor()) {
                database.setDefaultSchemaName("public");
                Liquibase liquibase = new Liquibase(resourcePath, resourceAccessor, database);
                liquibase.update(new Contexts(), new LabelExpression());
            } catch (Exception e) {
                if (e instanceof LiquibaseException liquibaseException) {
                    throw liquibaseException;
                }
                throw new LiquibaseException("Unable to load the migration changelog", e);
            }
        }
    }
}