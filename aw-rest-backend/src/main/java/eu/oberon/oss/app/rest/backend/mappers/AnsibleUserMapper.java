package eu.oberon.oss.app.rest.backend.mappers;

import eu.oberon.oss.app.aw.GenericMapper;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserSummaryDto;
import org.mapstruct.Mapper;

@Mapper
public interface AnsibleUserMapper extends GenericMapper<AnsibleUser, AnsibleUserDto> {

    AnsibleUserSummaryDto toSummaryDTO(AnsibleUser entity);
}
