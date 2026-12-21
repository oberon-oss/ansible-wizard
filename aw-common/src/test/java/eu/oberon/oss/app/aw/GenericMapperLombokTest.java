package eu.oberon.oss.app.aw;

import org.junit.jupiter.api.Test;
import org.mapstruct.Mapper;
import org.springframework.stereotype.Component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenericMapperLombokTest {

    @Test
    void mapsLombokPropertiesUsingSpringAsTheDefaultComponentModel() {
        var entity = new LombokEntity();
        entity.setName("ansible");

        var dto = new LombokEntityMapperImpl().toDTO(entity);

        assertEquals("ansible", dto.getName());
        assertTrue(LombokEntityMapperImpl.class.isAnnotationPresent(Component.class));
    }
}

@lombok.Data
class LombokEntity {
    private String name;
}

@lombok.Data
class LombokEntityDto {
    private String name;
}

@Mapper
interface LombokEntityMapper extends GenericMapper<LombokEntity, LombokEntityDto> {
}
