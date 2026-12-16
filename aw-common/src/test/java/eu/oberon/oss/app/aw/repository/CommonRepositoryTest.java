package eu.oberon.oss.app.aw.repository;

import eu.oberon.oss.app.aw.entity.AuditedEntityTestFixture;
import eu.oberon.oss.app.aw.entity.BaseEntity;
import eu.oberon.oss.app.aw.entity.BaseEntityTestFixture;
import eu.oberon.oss.app.aw.entity.VersionedAuditedEntityTestFixture;
import eu.oberon.oss.app.aw.entity.VersionedEntityTestFixture;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class CommonRepositoryTest {

    @Autowired
    private BaseEntityTestRepository baseEntityRepository;

    @Autowired
    private VersionedEntityTestRepository versionedEntityRepository;

    @Autowired
    private AuditedEntityTestRepository auditedEntityRepository;

    @Autowired
    private VersionedAuditedEntityTestRepository versionedAuditedEntityRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void baseRepositoryProvidesCrudForUuidEntities() {
        BaseEntityTestFixture entity = new BaseEntityTestFixture();
        entity.setName("base");

        BaseEntityTestFixture loaded = saveAndReload(baseEntityRepository, entity);

        assertEquals("base", loaded.getName());
        assertDeleted(baseEntityRepository, loaded);
    }

    @Test
    void versionedRepositoryPersistsAndIncrementsTheVersion() {
        VersionedEntityTestFixture entity = new VersionedEntityTestFixture();
        entity.setName("before update");

        VersionedEntityTestFixture loaded = saveAndReload(versionedEntityRepository, entity);
        UUID id = loaded.getId();
        assertEquals(0L, loaded.getVersion());
        assertEquals("before update", loaded.getName());

        loaded.setName("after update");
        VersionedEntityTestFixture updated = versionedEntityRepository.saveAndFlush(loaded);
        assertEquals(1L, updated.getVersion());

        entityManager.clear();
        VersionedEntityTestFixture reloaded = versionedEntityRepository.findById(id).orElseThrow();
        assertEquals("after update", reloaded.getName());
        assertEquals(1L, reloaded.getVersion());
        assertDeleted(versionedEntityRepository, reloaded);
    }

    @Test
    void auditedRepositoryProvidesCrudForAuditedEntities() {
        AuditedEntityTestFixture entity = new AuditedEntityTestFixture();
        entity.setName("audited");

        AuditedEntityTestFixture loaded = saveAndReload(auditedEntityRepository, entity);

        assertEquals("audited", loaded.getName());
        assertDeleted(auditedEntityRepository, loaded);
    }

    @Test
    void versionedAuditedRepositoryPersistsAuditedVersionedEntities() {
        VersionedAuditedEntityTestFixture entity = new VersionedAuditedEntityTestFixture();
        entity.setName("versioned and audited");

        VersionedAuditedEntityTestFixture loaded = saveAndReload(versionedAuditedEntityRepository, entity);

        assertEquals("versioned and audited", loaded.getName());
        assertNotNull(loaded.getVersion());
        assertDeleted(versionedAuditedEntityRepository, loaded);
    }

    private <T extends BaseEntity> T saveAndReload(BaseRepository<T> repository, T entity) {
        T saved = repository.saveAndFlush(entity);
        UUID id = saved.getId();
        assertNotNull(id);
        assertTrue(repository.existsById(id));
        assertEquals(1, repository.count());

        entityManager.clear();
        T loaded = repository.findById(id).orElseThrow();
        assertEquals(id, loaded.getId());
        return loaded;
    }

    private <T extends BaseEntity> void assertDeleted(BaseRepository<T> repository, T entity) {
        repository.deleteById(entity.getId());
        assertFalse(repository.existsById(entity.getId()));
    }
}
