package eu.oberon.oss.app.aw.db;

import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.DatabaseException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

final class CentralLiquibaseDatabase {

    private static final Set<Database> OPEN_DATABASES = ConcurrentHashMap.newKeySet();
    private static final AtomicReference<DataSource> dataSource = new AtomicReference<>();

    private CentralLiquibaseDatabase() {
    }

    static void setDataSource(DataSource centralDataSource) {
        dataSource.set(centralDataSource);
    }

    static Database open(String targetDatabase) throws DatabaseException {
        DataSource centralDataSource = dataSource.get();
        if (centralDataSource == null) {
            throw new DatabaseException("The central Liquibase datasource has not been configured");
        }

        Connection connection = null;
        try {
            connection = centralDataSource.getConnection();
            if (targetDatabase != null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT set_config('app.target_database', ?, false)")) {
                    statement.setString(1, targetDatabase);
                    statement.execute();
                }
            }
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            database.setDefaultSchemaName("public");
            database.setLiquibaseSchemaName("public");
            OPEN_DATABASES.add(database);
            return database;
        } catch (SQLException | DatabaseException e) {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException closeException) {
                    e.addSuppressed(closeException);
                }
            }
            throw new DatabaseException("Unable to connect to the central Liquibase database", e);
        }
    }

    static void close(Database database) {
        if (database == null) {
            return;
        }
        OPEN_DATABASES.remove(database);
        try {
            if (!database.getConnection().isClosed()) {
                database.close();
            }
        } catch (DatabaseException e) {
            throw new IllegalStateException("Unable to close the central Liquibase database connection", e);
        }
    }

    static void closeAll() {
        for (Database database : OPEN_DATABASES.toArray(Database[]::new)) {
            close(database);
        }
    }
}