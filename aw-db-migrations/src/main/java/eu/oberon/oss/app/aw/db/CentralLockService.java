package eu.oberon.oss.app.aw.db;

import liquibase.database.Database;
import liquibase.exception.DatabaseException;
import liquibase.lockservice.StandardLockService;

public class CentralLockService extends StandardLockService {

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
            centralDatabase = CentralLiquibaseDatabase.open(null);
            super.setDatabase(centralDatabase);
        } catch (DatabaseException e) {
            throw new IllegalStateException("Unable to use central Liquibase lock", e);
        }
    }

    @Override
    public void destroy() {
        try {
            super.destroy();
        } catch (DatabaseException e) {
            throw new IllegalStateException("Unable to release the central Liquibase lock", e);
        } finally {
            CentralLiquibaseDatabase.close(centralDatabase);
            centralDatabase = null;
        }
    }
}