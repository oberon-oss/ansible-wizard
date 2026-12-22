package eu.oberon.oss.app.aw.db;

import eu.oberon.oss.app.rest.backend.entity.AnsibleConnection;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.entity.ControlNode;
import eu.oberon.oss.app.rest.backend.entity.NodeLogin;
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
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
            assertEquals(10, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' " +
                            "AND table_name IN ('control_nodes', 'ansible_connections', 'control_nodes_aud', " +
                            "'ansible_connections_aud', 'ansible_users', 'node_logins', 'ansible_users_aud', " +
                            "'node_logins_aud', 'ansible_user_field_change', 'revinfo')"));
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
                            "'address', 'control_node_id')))") );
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
                    "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                            "AND table_name = 'ansible_users' AND constraint_name = 'uk_ansible_users_name' " +
                            "AND constraint_type = 'UNIQUE'"));
            assertEquals(1, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                            "AND table_name = 'ansible_users' AND column_name = 'enabled' " +
                            "AND column_default = 'false'"));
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
            assertEquals(4, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                            "AND table_name IN ('control_nodes_aud', 'ansible_connections_aud', " +
                            "'ansible_users_aud', 'node_logins_aud') " +
                            "AND constraint_type = 'FOREIGN KEY'"));
            assertEquals(7, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                            "AND table_name = 'ansible_user_field_change'"));
            assertEquals(2, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                            "AND table_name = 'ansible_user_field_change' " +
                            "AND constraint_name IN ('ck_ansible_user_field_change_field_name', " +
                            "'ck_ansible_user_field_change_modification_type') " +
                            "AND constraint_type = 'CHECK'"));
            assertEquals(1, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = 'public' " +
                            "AND table_name = 'ansible_user_field_change' " +
                            "AND constraint_name = 'fk_ansible_user_field_change_user' " +
                            "AND constraint_type = 'FOREIGN KEY'"));
            assertEquals(1, queryInt(connection,
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'public' " +
                            "AND table_name = 'ansible_user_field_change' AND column_name = 'changed_at' " +
                            "AND column_default IS NOT NULL AND is_nullable = 'NO'"));
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl("postgres"), "postgres", "postgres")) {
            assertEquals(23, queryInt(connection,
                    "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                            "AND target_database = 'db_backend'"));
            assertEquals(20, queryInt(connection,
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
            for (String database : new String[]{"db_gui", "db_auth"}) {
                assertEquals(0, queryInt(connection,
                        "SELECT COUNT(*) FROM public.databasechangelog WHERE author = 'TigerLilly64' " +
                                "AND target_database = '" + database + "'"));
            }
        }

        for (String database : new String[]{"db_gui", "db_auth"}) {
            try (Connection connection = DriverManager.getConnection(jdbcUrl(database), "postgres", "postgres")) {
                assertEquals(0, queryInt(connection,
                        "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' " +
                                "AND table_name IN ('control_nodes', 'ansible_connections', 'control_nodes_aud', " +
                                "'ansible_connections_aud', 'ansible_users', 'node_logins', 'ansible_users_aud', " +
                                "'node_logins_aud', 'revinfo')"));
            }
        }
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

            try (Connection connection = DriverManager.getConnection(jdbcUrl("db_backend"),
                    "usr_backend", "backend")) {
                assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM revinfo"));
                assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM control_nodes_aud"));
                assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM ansible_connections_aud"));
                assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM ansible_users_aud"));
                assertEquals(1, queryInt(connection, "SELECT COUNT(*) FROM node_logins_aud"));
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private static int queryInt(Connection connection, String query) throws SQLException {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(query)) {
            result.next();
            return result.getInt(1);
        }
    }

}