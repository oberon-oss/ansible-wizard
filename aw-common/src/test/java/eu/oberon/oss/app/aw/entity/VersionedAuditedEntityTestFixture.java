package eu.oberon.oss.app.aw.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@Entity
@Table(name = "versioned_audited_entity_test")
public class VersionedAuditedEntityTestFixture extends VersionedAuditedEntity {

    private String name;

}
