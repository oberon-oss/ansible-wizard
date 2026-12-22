package eu.oberon.oss.app.aw;

import eu.oberon.oss.app.aw.entity.BaseEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.Mapper;
import org.springframework.stereotype.Component;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenericMapperLombokTest {

    @Test
    void mapsLombokPropertiesUsingSpringAsTheDefaultComponentModel() {
        var entity = new LombokEntity();
        entity.setId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
        entity.setName("ansible");

        var dto = new LombokEntityMapperImpl().toDTO(entity);

        assertEquals(entity.getId(), dto.getId());
        assertEquals("ansible", dto.getName());
        assertTrue(LombokEntityMapperImpl.class.isAnnotationPresent(Component.class));
    }

    @Test
    void updateEntityPreservesTheBaseEntityId() {
        var entity = new LombokEntity();
        entity.setId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
        entity.setName("before");
        var dto = new LombokEntityDto();
        dto.setId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
        dto.setName("after");

        new LombokEntityMapperImpl().updateEntity(dto, entity);

        assertEquals(UUID.fromString("11111111-1111-1111-1111-111111111111"), entity.getId());
        assertEquals("after", entity.getName());
    }
}

@lombok.Getter
@lombok.Setter
class LombokEntity extends BaseEntity {
    private String name;
}

@lombok.Data
class LombokEntityDto {
    private UUID id;
    private String name;
}

@Mapper
interface LombokEntityMapper extends GenericMapper<LombokEntity, LombokEntityDto> {
}
