package eu.oberon.oss.app.aw.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@Entity
@Table(name = "versioned_entity_test")
public class VersionedEntityTestFixture extends VersionedEntity {

    private String name;

}
