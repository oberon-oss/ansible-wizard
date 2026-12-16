package eu.oberon.oss.app.aw.repository;

import eu.oberon.oss.app.aw.entity.VersionedEntity;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface VersionedRepository<T extends VersionedEntity> extends BaseRepository<T> {
}
