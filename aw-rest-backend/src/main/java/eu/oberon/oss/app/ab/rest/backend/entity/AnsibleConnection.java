package eu.oberon.oss.app.ab.rest.backend.entity;

import eu.oberon.oss.app.aw.entity.VersionedAuditedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.envers.Audited;

import java.net.InetAddress;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "ansible_connections")
@Audited
public class AnsibleConnection extends VersionedAuditedEntity {

    private String fullyQualifiedDomainName;

    private InetAddress address;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "control_node_id", nullable = false)
    private ControlNode controlNode;
}
