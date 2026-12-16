package eu.oberon.oss.app.aw.db;

import liquibase.database.Database;
import liquibase.exception.DatabaseException;
import liquibase.plugin.Plugin;
import liquibase.changelog.StandardChangeLogHistoryService;

public class CentralChangeLogHistoryService extends StandardChangeLogHistoryService {

    @Override
    public int getPriority() {
        return Plugin.PRIORITY_SPECIALIZED;
    }

    @Override
    public boolean supports(Database database) {
        return CentralLiquibaseMetadataDatabase.supports(database);
    }

    @Override
    public void setDatabase(Database database) {
        super.setDatabase(CentralLiquibaseMetadataDatabase.openFor(database, "DATABASECHANGELOG"));
    }

    @Override
    public void destroy() throws DatabaseException {
        Database metadataDatabase = getDatabase();
        try {
            super.destroy();
        } finally {
            CentralLiquibaseMetadataDatabase.close(metadataDatabase);
        }
    }
}
