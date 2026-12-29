package eu.oberon.oss.app.aw.db;

import eu.oberon.oss.app.rest.backend.entity.AnsibleConnection;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.entity.ControlNode;
import eu.oberon.oss.app.rest.backend.entity.NodeLogin;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
class BackendSchemaChangelogIntegrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = createPostgresContainer();

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> jdbcUrl("postgres"));
        registry.add("spring.datasource.username", () -> "liquibase");
        registry.add("spring.datasource.password", () -> "liquibase");
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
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
    void createsControlNodeRelationshipAndAuditHistoryInBackendDatabaseOnly() throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl("db_backend"), "postgres", "postgres")) {
            assertBackendCoreSchema(connection);
            assertAnsibleUserSchema(connection);
            assertRevisionAndAddressSchema(connection);
            assertFieldChangeSchema(connection);
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl("postgres"), "postgres", "postgres")) {
            assertBackendChangelog(connection);
            assertNoChangelogForDatabase(connection, "db_gui");
            assertAuthChangelog(connection);
        }

        for (String database : new String[]{"db_gui", "db_auth"}) {
            assertBackendTablesAbsent(database);
        }
        try (Connection connection = DriverManager.getConnection(jdbcUrl("db_auth"), "postgres", "postgres")) {
            assertAuthSchema(connection);
        }
    }

    private static void assertBackendCoreSchema(Connection connection) throws SQLException {
        assertEquals(10, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' " +
                        "AND table_name IN ('control_nodes', 'ansible_connections', 'control_nodes_aud', " +
                        "'ansible_connections_aud', 'ansible_users', 'node_logins', 'ansible_users_aud', " +
                        "'node_logins_aud', 'ansible_user_field_changes', 'revinfo')"));
        try (var statement = connection.createStatement();
             var result = statement.executeQuery(
                     "SELECT is_nullable FROM information_schema.columns WHERE table_schema = 'public' " +
                             "AND table_name = 'ansible_connections' AND column_name = 'control_node_id'")) {
            result.next();
            assertEquals("NO", result.getString(1));
        }
        assertEquals(3, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name IN ('ansible_connections', 'node_logins') " +
                        "AND constraint_type = 'FOREIGN KEY'"));
        assertEquals(20, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND ((table_name = 'control_nodes_aud' AND column_name IN " +
                        "('id', 'rev', 'revtype', 'version', 'created_date', 'created_by', " +
                        "'last_modified_date', 'updated_by', 'control_node_name')) OR " +
                        "(table_name = 'ansible_connections_aud' AND column_name IN " +
                        "('id', 'rev', 'revtype', 'version', 'created_date', 'created_by', " +
                        "'last_modified_date', 'updated_by', 'fully_qualified_domain_name', " +
                        "'address', 'control_node_id')))"));
        assertEquals(4, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name IN ('control_nodes_aud', 'ansible_connections_aud', " +
                        "'ansible_users_aud', 'node_logins_aud') " +
                        "AND constraint_type = 'FOREIGN KEY'"));
    }

    private static void assertAnsibleUserSchema(Connection connection) throws SQLException {
        assertEquals(4, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name IN ('ansible_users', 'ansible_users_aud') " +
                        "AND column_name IN ('name', 'ssh_username')"));
        assertEquals(2, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_users' " +
                        "AND column_name IN ('ssh_public_key', 'ssh_private_key') AND data_type = 'text'"));
        assertEquals(0, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_users_aud' " +
                        "AND column_name IN ('ssh_public_key', 'ssh_private_key', 'ssh_user_password', " +
                        "'ssh_private_key_passphrase')"));
        assertEquals(2, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_users' AND column_name IN ('name', 'ssh_username') " +
                        "AND is_nullable = 'NO'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_users' AND column_name = 'deleted' " +
                        "AND data_type = 'boolean' AND column_default = 'false' AND is_nullable = 'NO'"));
        assertEquals(0, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_users' AND constraint_type = 'UNIQUE'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'public' " +
                        "AND tablename = 'ansible_users' " +
                        "AND indexname = 'uk_ansible_users_active_name' " +
                        "AND indexdef ILIKE '% WHERE (deleted = false)'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_users' AND column_name = 'enabled' " +
                        "AND column_default = 'false'"));
    }

    private static void assertRevisionAndAddressSchema(Connection connection) throws SQLException {
        assertEquals(2, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'revinfo' AND column_name IN ('rev', 'revtstmp')"));
        assertEquals(2, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name IN ('ansible_connections', 'ansible_connections_aud') " +
                        "AND column_name = 'address' AND udt_name = 'inet'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.sequences WHERE sequence_schema = 'public' " +
                        "AND sequence_name = 'revinfo_seq'"));
    }

    private static void assertFieldChangeSchema(Connection connection) throws SQLException {
        assertEquals(7, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_user_field_changes'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_user_field_changes' AND column_name = 'modification_type' " +
                        "AND udt_name = 'varchar'"));
        assertEquals(2, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_user_field_changes' " +
                        "AND constraint_name IN ('ck_ansible_user_field_changes_field_name', " +
                        "'ck_ansible_user_field_changes_modification_type') " +
                        "AND constraint_type = 'CHECK'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_user_field_changes' " +
                        "AND constraint_name = 'fk_ansible_user_field_changes_user' " +
                        "AND constraint_type = 'FOREIGN KEY'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'ansible_user_field_changes' AND column_name = 'changed_at' " +
                        "AND column_default IS NOT NULL AND is_nullable = 'NO'"));
    }

    private static void assertBackendChangelog(Connection connection) throws SQLException {
        assertEquals(24, queryInt(connection,
                "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                        "AND target_database = 'db_backend'"));
        assertEquals(21, queryInt(connection,
                "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                        "AND target_database = 'db_backend' " +
                        "AND filename LIKE 'db/changelog-backend/%'"));
        assertEquals(3, queryInt(connection,
                "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                        "AND target_database = 'db_backend' " +
                        "AND filename LIKE 'db/changelog/revision/%'"));
        assertEquals(2, queryInt(connection,
                "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                        "AND target_database = 'db_backend' " +
                        "AND id IN ('backend-set-ansible-connections-address-type', " +
                        "'backend-set-ansible-connections-audit-address-type')"));
    }

    @SuppressWarnings("SameParameterValue")
    private static void assertNoChangelogForDatabase(Connection connection, String database) throws SQLException {
        assertEquals(0, queryInt(connection,
                "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                        "AND target_database = '" + database + "'"));
    }

    private static void assertAuthChangelog(Connection connection) throws SQLException {
        assertEquals(6, queryInt(connection,
                "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                        "AND target_database = 'db_auth' " +
                        "AND id IN ('auth-create-users-and-roles', 'auth-create-security-settings', " +
                        "'auth-update-argon2-character-set', 'auth-create-user-profiles', " +
                        "'auth-add-role-description', " +
                        "'auth-add-nine-to-password-digits') " +
                        "AND filename LIKE 'db/changelog-auth/%'"));
    }

    private static void assertBackendTablesAbsent(String database) throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl(database), "postgres", "postgres")) {
            assertEquals(0, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' " +
                            "AND table_name IN ('control_nodes', 'ansible_connections', 'control_nodes_aud', " +
                            "'ansible_connections_aud', 'ansible_users', 'node_logins', 'ansible_users_aud', " +
                            "'node_logins_aud', 'revinfo')"));
        }
    }

    private static void assertAuthSchema(Connection connection) throws SQLException {
        assertEquals(4, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' " +
                        "AND table_name IN ('auth_users', 'auth_roles', 'auth_user_roles', 'auth_user_profiles')"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_security_settings'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM auth_security_settings WHERE id = 1 AND version = 1 " +
                        "AND argon2_type = 2 AND argon2_version = 19 AND argon2_iterations = 20 " +
                        "AND argon2_memory_limit = 1024 AND argon2_parallelism = 8 " +
                        "AND argon2_salt_length = 16 AND argon2_hash_length = 48 " +
                        "AND argon2_character_set = 'UTF-8' AND min_upper_case_letters = 1 " +
                        "AND min_lower_case_letters = 1 AND min_digits = 1 AND min_symbols = 1 " +
                        "AND min_password_length = 8 AND max_password_length = 25 " +
                        "AND lower_case_characters = 'abcdefghijklmnopqrstuvwxyz' " +
                        "AND upper_case_characters = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ' " +
                        "AND digits_characters = '0123456789' " +
                        "AND symbols_characters = '!#$%&*+,-./:;<=>?^_~' AND updated_by = 'system'"));
        assertEquals(64, queryInt(connection,
                "SELECT character_maximum_length FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_security_settings' AND column_name = 'argon2_character_set'"));
        assertEquals(0, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_security_settings' " +
                        "AND constraint_name = 'ck_auth_security_settings_utf8'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_users' AND column_name = 'must_change_password' " +
                        "AND is_nullable = 'NO'"));
        assertEquals(255, queryInt(connection,
                "SELECT character_maximum_length FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_users' AND column_name = 'password_hash'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_roles' AND column_name = 'description' " +
                        "AND character_maximum_length = 255 AND is_nullable = 'NO'"));
        assertEquals(2, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_user_roles' AND constraint_type = 'FOREIGN KEY'"));
        assertEquals(3, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_user_profiles' " +
                        "AND column_name IN ('first_name', 'last_name', 'email') AND is_nullable = 'NO'"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                        "AND table_name = 'auth_user_profiles' AND constraint_type = 'FOREIGN KEY'"));
    }

    @Test
    void persistsEnversRevisionUsingBackendDatabaseSchema() throws SQLException {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.JAKARTA_JDBC_DRIVER, "org.postgresql.Driver")
                .applySetting(AvailableSettings.JAKARTA_JDBC_URL, jdbcUrl("db_backend"))
                .applySetting(AvailableSettings.JAKARTA_JDBC_USER, "usr_backend")
                .applySetting(AvailableSettings.JAKARTA_JDBC_PASSWORD, "backend")
                .applySetting(AvailableSettings.HBM2DDL_AUTO, "validate")
                .applySetting(AvailableSettings.PHYSICAL_NAMING_STRATEGY,
                        PhysicalNamingStrategySnakeCaseImpl.class.getName())
                .build();

        try (SessionFactory sessionFactory = new MetadataSources(registry)
                .addAnnotatedClass(ControlNode.class)
                .addAnnotatedClass(AnsibleConnection.class)
                .addAnnotatedClass(AnsibleUser.class)
                .addAnnotatedClass(NodeLogin.class)
                .buildMetadata()
                .buildSessionFactory()) {
            ControlNode controlNode = ControlNode.builder()
                    .controlNodeName("audit-test-control-node")
                    .build();
            AnsibleConnection ansibleConnection = AnsibleConnection.builder()
                    .fullyQualifiedDomainName("audit-test.example")
                    .build();
            ansibleConnection.setControlNode(controlNode);
            controlNode.setAnsibleConnections(Set.of(ansibleConnection));
            AnsibleUser ansibleUser = AnsibleUser.builder()
                    .name("audit-test-user")
                    .sshUsername("audit-test-user")
                    .build();
            NodeLogin nodeLogin = NodeLogin.builder()
                    .ansibleUser(ansibleUser)
                    .ansibleConnection(ansibleConnection)
                    .build();

            try (var session = sessionFactory.openSession()) {
                var transaction = session.beginTransaction();
                session.persist(controlNode);
                session.persist(ansibleUser);
                session.persist(nodeLogin);
                transaction.commit();
            }

            try (var session = sessionFactory.openSession()) {
                var transaction = session.beginTransaction();
                session.remove(session.find(AnsibleUser.class, ansibleUser.getId()));
                transaction.commit();
            }

            AnsibleUser replacementUser = AnsibleUser.builder()
                    .name("audit-test-user")
                    .sshUsername("replacement-user")
                    .build();
            try (var session = sessionFactory.openSession()) {
                var transaction = session.beginTransaction();
                session.persist(replacementUser);
                transaction.commit();
            }

            try (var session = sessionFactory.openSession()) {
                assertSoftDeletedUserIsHidden(session, ansibleUser.getId(), replacementUser.getId());
            }

            try (Connection connection = DriverManager.getConnection(jdbcUrl("db_backend"),
                    "usr_backend", "backend")) {
                assertAuditHistory(connection);
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private static void assertSoftDeletedUserIsHidden(Session session, UUID deletedUserId, UUID replacementUserId) {
        assertNull(session.find(AnsibleUser.class, deletedUserId));
        assertNotNull(session.find(AnsibleUser.class, replacementUserId));
        assertEquals(1, session.createQuery("from AnsibleUser", AnsibleUser.class).getResultList().size());
    }

    private static void assertAuditHistory(Connection connection) throws SQLException {
        assertRevisionAndRelationshipAuditRows(connection);
        assertAnsibleUserAuditRows(connection);
    }

    private static void assertRevisionAndRelationshipAuditRows(Connection connection) throws SQLException {
        assertEquals(3, queryInt(connection, "SELECT COUNT(*) FROM revinfo"));
        assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM control_nodes_aud"));
        assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM ansible_connections_aud"));
        assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM node_logins_aud"));
    }

    private static void assertAnsibleUserAuditRows(Connection connection) throws SQLException {
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM ansible_users WHERE name = 'audit-test-user' AND deleted"));
        assertEquals(1, queryInt(connection,
                "SELECT COUNT(*) FROM ansible_users WHERE name = 'audit-test-user' AND NOT deleted"));
        assertEquals(3, queryInt(connection, "SELECT COUNT(*) FROM ansible_users_aud"));
        assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM ansible_users_aud WHERE revtype = 2"));
    }

    private static int queryInt(Connection connection, String query) throws SQLException {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(query)) {
            result.next();
            return result.getInt(1);
        }
    }

}