package eu.oberon.oss.app.ab.rest.backend.entity;

import eu.oberon.oss.app.aw.entity.VersionedAuditedEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.envers.Audited;

import java.util.Set;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "control_nodes")
@Audited
public class ControlNode extends VersionedAuditedEntity {

    private String controlNodeName;

    @OneToMany(mappedBy = "controlNode", cascade = CascadeType.ALL)
    private Set<AnsibleConnection> ansibleConnections;
}
