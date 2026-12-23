package eu.oberon.oss.app.rest.backend.entity;

import eu.oberon.oss.app.aw.entity.VersionedAuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "ansible_users")
@SoftDelete(columnName = "deleted")
@Audited
public class AnsibleUser extends VersionedAuditedEntity {

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "boolean default false")
    private boolean enabled;

    @Column(nullable = false)
    private String sshUsername;

    @Column(columnDefinition = "text")
    @NotAudited
    private String sshPublicKey;

    @Column(columnDefinition = "text")
    @NotAudited
    private String sshPrivateKey;

    @NotAudited
    private String sshUserPassword;

    @NotAudited
    private String sshPrivateKeyPassphrase;

}
