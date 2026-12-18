package eu.oberon.oss.app.aw.db;

import liquibase.changelog.StandardChangeLogHistoryService;
import liquibase.database.Database;
import liquibase.exception.DatabaseException;

import java.sql.SQLException;
import java.sql.Statement;

public class CentralChangeLogHistoryService extends StandardChangeLogHistoryService {

    private Database centralDatabase;

    @Override
    public int getPriority() {
        return 10;
    }

    @Override
    public boolean supports(Database database) {
        return "postgresql".equalsIgnoreCase(database.getShortName());
    }

    @Override
    public void setDatabase(Database database) {
        CentralLiquibaseDatabase.close(centralDatabase);
        try {
            centralDatabase = CentralLiquibaseDatabase.open(database.getConnection().getCatalog());
            super.setDatabase(centralDatabase);
        } catch (DatabaseException e) {
            throw new IllegalStateException("Unable to use central Liquibase history", e);
        }
    }

    @Override
    public void init() throws DatabaseException {
        super.init();
        try (Statement statement = getDatabase().getConnection().getUnderlyingConnection().createStatement()) {
            statement.execute("ALTER TABLE public.databasechangelog " +
                    "ADD COLUMN IF NOT EXISTS target_database text");
            statement.execute("ALTER TABLE public.databasechangelog " +
                    "ALTER COLUMN target_database SET DEFAULT current_setting('app.target_database', true)");
            statement.execute("ALTER TABLE public.databasechangelog ENABLE ROW LEVEL SECURITY");
            statement.execute("ALTER TABLE public.databasechangelog FORCE ROW LEVEL SECURITY");
            statement.execute("DROP POLICY IF EXISTS aw_target_database_history ON public.databasechangelog");
            statement.execute("CREATE POLICY aw_target_database_history ON public.databasechangelog " +
                    "USING (target_database = current_setting('app.target_database', true)) " +
                    "WITH CHECK (target_database = current_setting('app.target_database', true))");
        } catch (SQLException e) {
            throw new DatabaseException("Unable to configure target-specific Liquibase history", e);
        }
    }

    @Override
    public void destroy() throws DatabaseException {
        try {
            super.destroy();
        } finally {
            CentralLiquibaseDatabase.close(centralDatabase);
            centralDatabase = null;
        }
    }
}