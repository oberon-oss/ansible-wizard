package eu.oberon.oss.app.ab.rest.backend.entity;

import eu.oberon.oss.app.aw.converters.PathAttributeConverter;
import eu.oberon.oss.app.aw.entity.VersionedAuditedEntity;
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

    private String username;

    private char[] password;

    private boolean enabled;

    @Convert(converter = PathAttributeConverter.class)
    private Path sshPublicKey;

    @Convert(converter = PathAttributeConverter.class)
    private Path sshPrivateKey;

    private char[] sshPrivateKeyPassphrase;

}
