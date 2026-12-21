package eu.oberon.oss.app.rest.backend.repository;

import eu.oberon.oss.app.aw.repository.VersionedAuditedRepository;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import jakarta.validation.constraints.NotNull;

public interface AnsibleUserRepository extends VersionedAuditedRepository<AnsibleUser> {
    boolean existsByName(@NotNull String name);
}
