package eu.oberon.oss.app.aw.repository;

import eu.oberon.oss.app.aw.entity.VersionedAuditedEntity;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface VersionedAuditedRepository<T extends VersionedAuditedEntity> extends VersionedRepository<T> {
}
