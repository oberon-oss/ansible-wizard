package eu.oberon.oss.app.rest.backend.mappers;

import eu.oberon.oss.app.aw.GenericMapper;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserSummaryDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Mapper for the entity {@link AnsibleUser} and its DTO {@link AnsibleUserDto}.
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
@Mapper
public interface AnsibleUserMapper extends GenericMapper<AnsibleUser, AnsibleUserDto> {

    /**
     * Maps an Ansible user entity to an Ansible user DTO.
     * <p>
     * The fields with sensitive information are ignored (not copied to the DTO).
     *
     * @param entity the Ansible user entity
     *
     * @return the Ansible user DTO
     *
     * @since 1.0.0
     */
    @Override
    @Mapping(target = "sshUserPassword", ignore = true)
    @Mapping(target = "sshPrivateKey", ignore = true)
    @Mapping(target = "sshPrivateKeyPassphrase", ignore = true)
    AnsibleUserDto toDTO(AnsibleUser entity);

    /**
     * Maps an Ansible user entity to an Ansible user summary DTO.
     * <p>
     *
     * @param entity the Ansible user entity
     *
     * @return the Ansible user summary DTO
     *
     * @throws NullPointerException if the entity is null
     * @since 1.0.0
     */
    AnsibleUserSummaryDto toSummaryDTO(AnsibleUser entity);
}
