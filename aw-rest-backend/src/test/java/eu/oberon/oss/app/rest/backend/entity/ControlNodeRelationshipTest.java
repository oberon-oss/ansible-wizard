package eu.oberon.oss.app.rest.backend.entity;

import org.hibernate.SessionFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.envers.AuditReaderFactory;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ControlNodeRelationshipTest {

    @Test
    void persistsControlNodeAndItsAnsibleConnections() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.JAKARTA_JDBC_DRIVER, "org.h2.Driver")
                .applySetting(AvailableSettings.JAKARTA_JDBC_URL, "jdbc:h2:mem:control-node-relations")
                .applySetting(AvailableSettings.JAKARTA_JDBC_USER, "sa")
                .applySetting(AvailableSettings.JAKARTA_JDBC_PASSWORD, "")
                .applySetting(AvailableSettings.HBM2DDL_AUTO, "create-drop")
                .build();

        try (SessionFactory sessionFactory = new MetadataSources(registry)
                .addAnnotatedClass(ControlNode.class)
                .addAnnotatedClass(AnsibleConnection.class)
                .addAnnotatedClass(AnsibleUser.class)
                .addAnnotatedClass(NodeLogin.class)
                .buildMetadata()
                .buildSessionFactory()) {
            ControlNode controlNode = ControlNode.builder()
                    .controlNodeName("control-node")
                    .build();
            AnsibleConnection ansibleConnection = AnsibleConnection.builder()
                    .fullyQualifiedDomainName("managed-node.example")
                    .build();
            ansibleConnection.setControlNode(controlNode);
            controlNode.setAnsibleConnections(Set.of(ansibleConnection));
            AnsibleUser ansibleUser = AnsibleUser.builder()
                    .name("ansible-user")
                    .sshUsername("ansible-user")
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
                ControlNode loadedControlNode = session.find(ControlNode.class, controlNode.getId());
                NodeLogin loadedNodeLogin = session.find(NodeLogin.class, nodeLogin.getId());

                assertEquals(1, loadedControlNode.getAnsibleConnections().size());
                assertEquals(controlNode.getId(), loadedControlNode.getAnsibleConnections().iterator().next()
                        .getControlNode().getId());
                assertEquals(ansibleUser.getId(), loadedNodeLogin.getAnsibleUser().getId());
                assertEquals(ansibleConnection.getId(), loadedNodeLogin.getAnsibleConnection().getId());
                assertEquals(1, AuditReaderFactory.get(session).getRevisions(ControlNode.class, controlNode.getId())
                        .size());
                assertEquals(1, AuditReaderFactory.get(session)
                        .getRevisions(AnsibleConnection.class, ansibleConnection.getId()).size());
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}