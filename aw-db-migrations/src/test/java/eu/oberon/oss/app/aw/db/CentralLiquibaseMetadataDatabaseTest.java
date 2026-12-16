package eu.oberon.oss.app.aw.db;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CentralLiquibaseMetadataDatabaseTest {

    @Test
    void mapsEachApplicationDatabaseToItsOwnHistoryTables() {
        assertEquals("BACKEND", CentralLiquibaseMetadataDatabase.tableSuffixFor("db_backend"));
        assertEquals("GUI", CentralLiquibaseMetadataDatabase.tableSuffixFor("db_gui"));
        assertEquals("SECURITY", CentralLiquibaseMetadataDatabase.tableSuffixFor("db_security"));
        assertEquals("AUTH", CentralLiquibaseMetadataDatabase.tableSuffixFor("db_auth"));
    }

    @Test
    void rejectsUnknownTargetDatabases() {
        assertThrows(IllegalArgumentException.class,
                () -> CentralLiquibaseMetadataDatabase.tableSuffixFor("postgres"));
    }
}
