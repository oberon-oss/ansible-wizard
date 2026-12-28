package eu.oberon.oss.app.rest.backend.repository;

import eu.oberon.oss.app.aw.repository.VersionedAuditedRepository;
import eu.oberon.oss.app.rest.backend.entity.ControlNode;
import org.springframework.stereotype.Repository;

@Repository
public interface ControleNodeRepository extends VersionedAuditedRepository<ControlNode> {
}
