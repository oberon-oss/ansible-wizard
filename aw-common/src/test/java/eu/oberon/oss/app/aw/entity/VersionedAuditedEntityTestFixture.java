package eu.oberon.oss.app.aw.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "versioned_audited_entity_test")
public class VersionedAuditedEntityTestFixture extends VersionedAuditedEntity {

    private String name;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
