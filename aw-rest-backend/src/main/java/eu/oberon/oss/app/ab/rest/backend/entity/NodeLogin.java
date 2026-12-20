package eu.oberon.oss.app.ab.rest.backend.entity;

import eu.oberon.oss.app.aw.entity.VersionedAuditedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.envers.Audited;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "node_logins")
@Audited
public class NodeLogin extends VersionedAuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ansible_user_id", nullable = false)
    private AnsibleUser ansibleUser;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ansible_connection_id", nullable = false)
    private AnsibleConnection ansibleConnection;
}
