package eu.oberon.oss.app.aw.entity;

import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.Audited;

@MappedSuperclass
@Audited
public abstract class VersionedAuditedEntity extends VersionedEntity {
}
