package eu.oberon.oss.app.rest.backend.repository;

import eu.oberon.oss.app.rest.backend.entity.ControlNode;
import eu.oberon.oss.app.aw.repository.VersionedAuditedRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ControleNodeRepository extends VersionedAuditedRepository<ControlNode> {
}
