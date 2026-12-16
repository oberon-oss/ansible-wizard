package eu.oberon.oss.app.aw.db;

import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.DatabaseException;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Locale;


final class CentralLiquibaseMetadataDatabase {

    private CentralLiquibaseMetadataDatabase() {
    }

    static boolean supports(Database database) {
        return "PostgreSQL".equalsIgnoreCase(database.getDatabaseProductName());
    }

    static Database openFor(Database targetDatabase, String tablePrefix) {
        try {
            String suffix = tableSuffixFor(targetDatabase.getConnection().getCatalog());
            String host = setting("DB_HOST", "localhost");
            String port = setting("DB_PORT", "5432");
            String url = setting("DB_METADATA_URL", "jdbc:postgresql://" + host + ":" + port + "/postgres");
            String username = setting("DB_METADATA_USERNAME", "usr_liquibase");
            String password = setting("DB_METADATA_PASSWORD", "liquibase");

            var connection = DriverManager.getConnection(url, username, password);
            Database metadataDatabase = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            metadataDatabase.setLiquibaseSchemaName(
                    setting("DB_METADATA_SCHEMA", "liquibase"));
            metadataDatabase.setDatabaseChangeLogTableName(tablePrefix + "_" + suffix);
            metadataDatabase.setDatabaseChangeLogLockTableName("DATABASECHANGELOGLOCK_" + suffix);
            return metadataDatabase;
        } catch (DatabaseException | SQLException exception) {
            throw new IllegalStateException("Could not connect to the central Liquibase metadata database", exception);
        }
    }

    private static String setting(String name, String defaultValue) {
        return System.getProperty(name, System.getenv().getOrDefault(name, defaultValue));
    }

    static String tableSuffixFor(String databaseName) {
        return switch (databaseName.toLowerCase(Locale.ROOT)) {
            case "db_backend" -> "BACKEND";
            case "db_gui" -> "GUI";
            case "db_security" -> "SECURITY";
            case "db_auth" -> "AUTH";
            default -> throw new IllegalArgumentException("Unsupported Liquibase target database: " + databaseName);
        };
    }

    static void close(Database database) throws DatabaseException {
        if (database != null) {
            database.close();
        }
    }
}
