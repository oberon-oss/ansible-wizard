package eu.oberon.oss.app.aw;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GenericMapperTest {

    private final GenericMapper<String, Integer> mapper = new GenericMapper<>() {
        @Override
        public Integer toDTO(String entity) {
            return Integer.valueOf(entity);
        }

        @Override
        public String toEntity(Integer dto) {
            return dto.toString();
        }
    };

    @Test
    void convertsCollectionsInBothDirections() {
        assertEquals(List.of(1, 2), mapper.toDTOs(List.of("1", "2")));
        assertEquals(List.of("1", "2"), mapper.toEntities(List.of(1, 2)));
    }

    @Test
    void convertsArraysInBothDirections() {
        assertEquals(List.of(1, 2), mapper.toDTOs(new String[]{"1", "2"}));
        assertEquals(List.of("1", "2"), mapper.toEntities(new Integer[]{1, 2}));
    }
}