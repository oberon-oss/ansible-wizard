package eu.oberon.oss.app.aw.repository;

import eu.oberon.oss.app.aw.entity.AuditedEntity;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface AuditedRepository<T extends AuditedEntity> extends BaseRepository<T> {
}
