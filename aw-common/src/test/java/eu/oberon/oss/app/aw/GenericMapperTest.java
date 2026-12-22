package eu.oberon.oss.app.aw;

import eu.oberon.oss.app.aw.entity.BaseEntityTestFixture;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GenericMapperTest {

    private final GenericMapper<BaseEntityTestFixture, String> mapper = new GenericMapper<>() {
        @Override
        public String toDTO(BaseEntityTestFixture entity) {
            return entity.getName();
        }

        @Override
        public BaseEntityTestFixture toEntity(String dto) {
            var entity = new BaseEntityTestFixture();
            entity.setName(dto);
            return entity;
        }

        @Override
        public void updateEntity(String dto, BaseEntityTestFixture entity) {
            entity.setName(dto);
        }
    };

    @Test
    void convertsCollectionsInBothDirections() {
        assertEquals(List.of("1", "2"), mapper.toDTOs(List.of(entity("1"), entity("2"))));
        assertEquals(List.of("1", "2"), mapper.toDTOs(mapper.toEntities(List.of("1", "2"))));
    }

    @Test
    void convertsArraysInBothDirections() {
        assertEquals(List.of("1", "2"), mapper.toDTOs(new BaseEntityTestFixture[]{entity("1"), entity("2")}));
        assertEquals(List.of("1", "2"), mapper.toDTOs(mapper.toEntities(new String[]{"1", "2"})));
    }

    private BaseEntityTestFixture entity(String name) {
        var entity = new BaseEntityTestFixture();
        entity.setName(name);
        return entity;
    }
}