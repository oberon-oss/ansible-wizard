package eu.oberon.oss.app.aw.entity;

import jakarta.persistence.MappedSuperclass;
import org.hibernate.envers.Audited;

@MappedSuperclass
@Audited
public abstract class VersionedAuditedEntity extends VersionedEntity {
}
