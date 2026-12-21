package eu.oberon.oss.app.rest.backend.entity;

import eu.oberon.oss.app.aw.converters.PathAttributeConverter;
import eu.oberon.oss.app.aw.entity.VersionedAuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import org.hibernate.envers.Audited;

import java.nio.file.Path;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "ansible_users")
@Audited
public class AnsibleUser extends VersionedAuditedEntity {

    @Column(nullable = false, unique = true)
    private String name;

    @Column(columnDefinition = "boolean default false")
    private boolean enabled;

    @Column(nullable = false)
    private String sshUsername;

    @Convert(converter = PathAttributeConverter.class)
    private Path sshPublicKeyPath;

    @Convert(converter = PathAttributeConverter.class)
    private Path sshPrivateKeyPath;

    private String sshUserPassword;

    private String sshPrivateKeyPassphrase;

}
