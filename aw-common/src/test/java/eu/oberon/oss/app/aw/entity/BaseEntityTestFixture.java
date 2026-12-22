package eu.oberon.oss.app.aw.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@SuppressWarnings("JpaDataSourceORMInspection")
@Setter
@Getter
@Entity
@Table(name = "base_entity_test")
public class BaseEntityTestFixture extends BaseEntity {

    private String name;

}
