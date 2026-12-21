package eu.oberon.oss.app.rest.backend.mappers;

import eu.oberon.oss.app.aw.GenericMapper;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import org.mapstruct.Mapper;

import java.nio.file.Path;

@Mapper
public interface AnsibleUserMapper extends GenericMapper<AnsibleUser, AnsibleUserDto> {

    default Path map(String value) {
        return value == null ? null : Path.of(value);
    }

    default String map(Path value) {
        return value == null ? null : value.toString();
    }
}

